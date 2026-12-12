package org.greeneyed.epl.librarian.services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.UrlEncodedFormEntity;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.Header;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.message.BasicNameValuePair;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.Pais;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Busca el país de los autores en Wikidata a partir de su nombre, con una sola
 * consulta SPARQL para cada lote de nombres.
 * <p>
 * Un nombre se asocia a las personas (P31 = Q5) cuya etiqueta o alias, en
 * castellano, en el valor por defecto o en otros idiomas habituales del
 * catálogo, coincide exactamente con él. Se busca el nombre tal cual, el nombre
 * normalizado y, si no aparece, sin el segundo apellido
 * ({@link VariantesNombre}). Las personas cuya etiqueta en castellano, el valor
 * por defecto o inglés coincide con el nombre tienen preferencia: los alias y
 * los otros idiomas solo cuentan si no hay ninguna. Si alguna de las personas
 * es escritora (P106), solo se tienen en cuenta las escritoras. El país es el
 * de nacionalidad (P27) o, si no tiene, el del lugar de nacimiento (P19, P17).
 * Entre varias personas con el mismo nombre se elige la que tiene muchos más
 * artículos en las distintas Wikipedias que las demás.
 * <p>
 * También busca el continente (P30) de los países de los autores ya
 * encontrados.
 */
@Component
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class ConsultaWikidata {

  static final String URL_SPARQL = "https://query.wikidata.org/sparql";

  /** Agente de usuario genérico de la aplicación, como pide Wikimedia. */
  static final String AGENTE_USUARIO = "EPL-Librarian (https://github.com/Verdoso/epl_librarian)";

  private static final String TIPO_RESPUESTA = "application/sparql-results+json";
  private static final Duration TIEMPO_MAXIMO_HTTP = Duration.ofSeconds(60);
  private static final Duration ESPERA_POR_DEFECTO = Duration.ofSeconds(60);
  /** Idiomas de las etiquetas que identifican mejor a un autor. */
  private static final List<String> IDIOMAS_PRINCIPALES = List.of("es", "mul", "en");

  /** Idiomas en los que se buscan las etiquetas y los alias. */
  private static final List<String> IDIOMAS = List.of("es", "mul", "en", "fr", "de", "it", "pt", "ca", "gl", "eu", "nl", "pl", "sv");
  private static final Pattern ID_WIKIDATA = Pattern.compile("^Q\\d+$");

  /**
   * Veces que el candidato con más artículos en Wikipedia debe superar al
   * siguiente para elegirlo entre homónimos.
   */
  static final int FACTOR_DOMINANTE = 3;

  /** Artículos en Wikipedia que necesita como mínimo un candidato dominante. */
  static final int MINIMO_ENLACES_DOMINANTE = 5;

  /**
   * Ocupaciones de escritor: escritor, autor, novelista, poeta, escritor
   * infantil, escritor de ciencia ficción, dramaturgo, guionista, periodista,
   * ensayista, traductor, historiador, filósofo, cuentista y editor.
   */
  private static final String OCUPACIONES_ESCRITOR = "wd:Q36180, wd:Q482980, wd:Q6625963, wd:Q49757, wd:Q4853732, wd:Q18844224, wd:Q214917, "
      + "wd:Q28389, wd:Q1930187, wd:Q11774202, wd:Q333634, wd:Q201788, wd:Q4964182, wd:Q15949613, wd:Q1607826";

  /**
   * Consulta del país de los autores. Se ejecuta en el orden escrito, empezando
   * por los nombres: con muchos nombres, el optimizador de Wikidata empieza por
   * todas las personas y la consulta no acaba a tiempo. Las coincidencias se
   * agrupan por persona y nombre, para no repetir el resto de la consulta en cada
   * idioma; {@code ?principal} vale 1 si alguna es con la etiqueta en un idioma
   * principal. Sin optimizador, {@code EXISTS} no filtra bien las ocupaciones,
   * por lo que se usa un {@code OPTIONAL}.
   */
  private static final String CONSULTA = """
      SELECT ?nombre ?autor ?principal ?escritor ?enlaces ?nacionalidadLabel ?paisNacimientoLabel WHERE {
        hint:Query hint:optimizer "None" .
        { SELECT ?nombre ?autor (MAX(?esPrincipal) AS ?principal) WHERE {
            VALUES ?etiqueta { %s }
            { ?autor rdfs:label ?etiqueta . BIND(IF(LANG(?etiqueta) IN (%s), 1, 0) AS ?esPrincipal) }
            UNION { ?autor skos:altLabel ?etiqueta . BIND(0 AS ?esPrincipal) }
            BIND(STR(?etiqueta) AS ?nombre)
          } GROUP BY ?nombre ?autor }
        ?autor wdt:P31 wd:Q5 .
        OPTIONAL { ?autor wdt:P106 ?ocupacion . FILTER(?ocupacion IN (%s)) }
        BIND(BOUND(?ocupacion) AS ?escritor)
        OPTIONAL { ?autor wikibase:sitelinks ?enlaces . }
        OPTIONAL { ?autor wdt:P27 ?nacionalidad . FILTER(?nacionalidad != wd:%s) }
        OPTIONAL { ?autor wdt:P19/wdt:P17 ?paisNacimiento . }
        SERVICE wikibase:label { bd:serviceParam wikibase:language "es,mul,en". }
      }
      """;

  /** Apátrida: Wikidata lo usa como nacionalidad, pero no es un país. */
  private static final String APATRIDA = "Q223050";

  /**
   * Continentes de los países de los autores: los del propio país (P30) o, si no
   * tiene, los del país de su capital (P36, P17, P30), que suele ser el caso de
   * los estados históricos.
   */
  private static final String CONSULTA_CONTINENTES = """
      SELECT ?paisLabel ?directo ?continente ?continenteLabel WHERE {
        VALUES ?autor { %s }
        { ?autor wdt:P27 ?pais . FILTER(?pais != wd:%s) } UNION { ?autor wdt:P19/wdt:P17 ?pais . }
        { ?pais wdt:P30 ?continente . BIND(true AS ?directo) }
        UNION { ?pais wdt:P36/wdt:P17/wdt:P30 ?continente . BIND(false AS ?directo) }
        SERVICE wikibase:label { bd:serviceParam wikibase:language "es,mul,en". }
      }
      """;

  /**
   * Continentes de Wikidata que se reparten entre los habituales: Eurasia y
   * Eurafrasia, en sus continentes; Oceanía insular, en Oceanía, y América
   * Central, en América del Norte, como hace Wikidata con México.
   */
  private static final Map<String, List<String>> EQUIVALENCIAS_CONTINENTES = Map.of("Eurasia", List.of("Asia", "Europa"), "Eurafrasia",
      List.of("África", "Asia", "Europa"), "Oceanía insular", List.of("Oceanía"), "América Central", List.of("América del Norte"));

  /**
   * País encontrado para un nombre.
   *
   * @param idWikidata identificador del autor en Wikidata, o nulo si no hay uno
   *                   único
   * @param pais       país o países separados por comas, o nulo si no se conoce
   * @param estado     resultado de la búsqueda
   */
  public record ResultadoPais(String idWikidata, String pais, EstadoPaisAutor estado) {
  }

  /**
   * Wikidata ha rechazado la consulta por superar su límite de uso.
   */
  @Getter
  public static class LimiteExcedido extends IOException {
    private static final long serialVersionUID = 1L;

    /** Tiempo que pide esperar antes de volver a consultar. */
    private final transient Duration espera;

    LimiteExcedido(Duration espera) {
      super("Wikidata pide esperar " + espera.toSeconds() + " s antes de volver a consultar");
      this.espera = espera;
    }
  }

  /**
   * Persona de Wikidata cuya etiqueta o alias coincide con un nombre; es
   * principal si coincide con la etiqueta en uno de los idiomas principales.
   */
  private record Candidato(String id, boolean principal, boolean escritor, int enlaces, SortedSet<String> nacionalidades,
      SortedSet<String> paisesNacimiento) {
    Candidato(String id) {
      this(id, false, false, 0, new TreeSet<>(), new TreeSet<>());
    }

    Candidato combina(boolean esPrincipal,
        boolean esEscritor,
        int enlacesFila) {
      return new Candidato(id, principal || esPrincipal, escritor || esEscritor, Math.max(enlaces, enlacesFila), nacionalidades, paisesNacimiento);
    }

    SortedSet<String> paises() {
      return nacionalidades.isEmpty() ? paisesNacimiento : nacionalidades;
    }
  }

  private final JsonMapper jsonMapper;

  /**
   * Busca en Wikidata el país de los autores indicados.
   *
   * @param nombres nombres de los autores; los repetidos se buscan una vez
   * @return resultado para cada nombre buscado, incluidos los no encontrados
   * @throws LimiteExcedido si Wikidata pide esperar antes de volver a consultar
   * @throws IOException    si la consulta falla o la respuesta no es válida
   */
  public Map<String, ResultadoPais> buscaPaises(Collection<String> nombres) throws IOException {
    if (nombres.isEmpty()) {
      return Map.of();
    }
    return interpreta(consulta(construyeConsulta(nombres)), nombres);
  }

  /**
   * Busca en Wikidata los continentes de los países de los autores indicados.
   *
   * @param idsAutores identificadores de Wikidata de los autores; se ignoran los
   *                   que no tienen el formato de un identificador
   * @return continentes de cada país de esos autores, por el nombre del país tal
   *         como aparece en el país de los autores; los países sin continente no
   *         se incluyen
   * @throws LimiteExcedido si Wikidata pide esperar antes de volver a consultar
   * @throws IOException    si la consulta falla o la respuesta no es válida
   */
  public Map<String, SortedSet<String>> buscaContinentes(Collection<String> idsAutores) throws IOException {
    String valores = idsAutores.stream()
        .filter(id -> id != null && ID_WIKIDATA.matcher(id)
            .matches())
        .distinct()
        .map(id -> "wd:" + id)
        .collect(Collectors.joining(" "));
    if (valores.isEmpty()) {
      return Map.of();
    }
    return interpretaContinentes(consulta(CONSULTA_CONTINENTES.formatted(valores, APATRIDA)));
  }

  private static String consulta(String sparql) throws IOException {
    HttpPost peticion = new HttpPost(URL_SPARQL);
    peticion.setHeader(HttpHeaders.ACCEPT, TIPO_RESPUESTA);
    peticion.setHeader(HttpHeaders.USER_AGENT, AGENTE_USUARIO);
    peticion.setEntity(new UrlEncodedFormEntity(List.of(new BasicNameValuePair("query", sparql)), StandardCharsets.UTF_8));
    try (CloseableHttpClient cliente = ClientesHttp.conTiempoMaximo(TIEMPO_MAXIMO_HTTP)) {
      return cliente.execute(peticion, ConsultaWikidata::leeRespuesta);
    }
  }

  private static String leeRespuesta(ClassicHttpResponse respuesta) throws IOException {
    int codigo = respuesta.getCode();
    if (codigo == HttpStatus.SC_TOO_MANY_REQUESTS) {
      throw new LimiteExcedido(esperaPedida(respuesta.getFirstHeader(HttpHeaders.RETRY_AFTER)));
    }
    if (codigo != HttpStatus.SC_OK) {
      throw new IOException("Wikidata ha respondido con el código " + codigo);
    }
    try {
      return EntityUtils.toString(respuesta.getEntity(), StandardCharsets.UTF_8);
    } catch (org.apache.hc.core5.http.ParseException e) {
      throw new IOException("Respuesta de Wikidata ilegible", e);
    }
  }

  /**
   * Interpreta la cabecera Retry-After en segundos.
   *
   * @param cabecera cabecera Retry-After, o nula si no viene
   * @return espera pedida, o la espera por defecto si no se entiende
   */
  static Duration esperaPedida(Header cabecera) {
    if (cabecera != null) {
      try {
        return Duration.ofSeconds(Long.parseLong(cabecera.getValue()
            .strip()));
      } catch (NumberFormatException e) {
        // Retry-After también admite una fecha HTTP: se usa la espera por defecto
        return ESPERA_POR_DEFECTO;
      }
    }
    return ESPERA_POR_DEFECTO;
  }

  /**
   * Construye la consulta SPARQL que busca a la vez todas las variantes de todos
   * los nombres, en cada uno de los idiomas de las etiquetas.
   *
   * @param nombres nombres de los autores
   * @return consulta SPARQL
   */
  static String construyeConsulta(Collection<String> nombres) {
    String valores = nombres.stream()
        .flatMap(nombre -> VariantesNombre.de(nombre)
            .stream()
            .map(VariantesNombre.Variante::texto))
        .distinct()
        .flatMap(nombre -> IDIOMAS.stream()
            .map(idioma -> literal(nombre) + "@" + idioma))
        .collect(Collectors.joining(" "));
    String principales = IDIOMAS_PRINCIPALES.stream()
        .map(idioma -> "\"" + idioma + "\"")
        .collect(Collectors.joining(", "));
    return CONSULTA.formatted(valores, principales, OCUPACIONES_ESCRITOR, APATRIDA);
  }

  /**
   * Convierte un nombre en un literal SPARQL entre comillas, escapando los
   * caracteres que podrían romper o alterar la consulta.
   *
   * @param nombre nombre del autor
   * @return literal SPARQL
   */
  static String literal(String nombre) {
    StringBuilder escapado = new StringBuilder("\"");
    nombre.codePoints()
        .forEach(caracter -> {
          switch (caracter) {
            case '\\' -> escapado.append("\\\\");
            case '"' -> escapado.append("\\\"");
            case '\n' -> escapado.append("\\n");
            case '\r' -> escapado.append("\\r");
            case '\t' -> escapado.append("\\t");
            default -> {
              if (!Character.isISOControl(caracter)) {
                escapado.appendCodePoint(caracter);
              }
            }
          }
        });
    return escapado.append('"')
        .toString();
  }

  /**
   * Interpreta la respuesta JSON de la consulta y decide el país de cada nombre
   * con la primera de sus variantes que encuentra a alguien.
   *
   * @param json    respuesta de Wikidata en formato SPARQL JSON
   * @param nombres nombres buscados
   * @return resultado para cada nombre buscado
   * @throws IOException si la respuesta no es un JSON válido
   */
  Map<String, ResultadoPais> interpreta(String json,
      Collection<String> nombres) throws IOException {
    Map<String, Map<String, Candidato>> candidatosPorNombre = new HashMap<>();
    for (JsonNode fila : filas(json)) {
      anadeFila(candidatosPorNombre, fila);
    }
    Map<String, ResultadoPais> resultados = new LinkedHashMap<>();
    nombres.forEach(nombre -> resultados.put(nombre, resuelveVariantes(VariantesNombre.de(nombre), candidatosPorNombre)));
    return resultados;
  }

  /**
   * Decide el país con la primera variante del nombre que encuentra a alguien;
   * una variante parcial solo cuenta si encuentra a escritores.
   */
  private static ResultadoPais resuelveVariantes(List<VariantesNombre.Variante> variantes,
      Map<String, Map<String, Candidato>> candidatosPorNombre) {
    for (VariantesNombre.Variante variante : variantes) {
      List<Candidato> candidatos = candidatosPorNombre.getOrDefault(variante.texto(), Map.of())
          .values()
          .stream()
          .filter(candidato -> !variante.parcial() || candidato.escritor())
          .toList();
      if (!candidatos.isEmpty()) {
        return resuelve(candidatos);
      }
    }
    return new ResultadoPais(null, null, EstadoPaisAutor.NO_ENCONTRADO);
  }

  /**
   * Interpreta la respuesta JSON de la consulta de continentes: para cada país,
   * los continentes del propio país o, si no tiene, los del país de su capital.
   *
   * @param json respuesta de Wikidata en formato SPARQL JSON
   * @return continentes de cada país, ya repartidos entre los habituales
   * @throws IOException si la respuesta no es un JSON válido
   */
  Map<String, SortedSet<String>> interpretaContinentes(String json) throws IOException {
    Map<String, SortedSet<String>> directos = new HashMap<>();
    Map<String, SortedSet<String>> porCapital = new HashMap<>();
    for (JsonNode fila : filas(json)) {
      String pais = limpiaPais(valor(fila, "paisLabel"));
      String continente = limpiaPais(valor(fila, "continenteLabel"));
      if (pais != null && continente != null) {
        (Boolean.parseBoolean(valor(fila, "directo")) ? directos : porCapital).computeIfAbsent(pais, clave -> new TreeSet<>())
            .addAll(EQUIVALENCIAS_CONTINENTES.getOrDefault(continente, List.of(continente)));
      }
    }
    Map<String, SortedSet<String>> continentes = new HashMap<>(porCapital);
    continentes.putAll(directos);
    return continentes;
  }

  private List<JsonNode> filas(String json) throws IOException {
    try {
      List<JsonNode> filas = new ArrayList<>();
      jsonMapper.readTree(json)
          .path("results")
          .path("bindings")
          .forEach(filas::add);
      return filas;
    } catch (JacksonException e) {
      throw new IOException("Respuesta de Wikidata con formato incorrecto", e);
    }
  }

  private static void anadeFila(Map<String, Map<String, Candidato>> candidatosPorNombre,
      JsonNode fila) {
    String nombre = valor(fila, "nombre");
    String id = idDe(valor(fila, "autor"));
    if (nombre.isEmpty() || !ID_WIKIDATA.matcher(id)
        .matches()) {
      return;
    }
    Map<String, Candidato> candidatos = candidatosPorNombre.computeIfAbsent(nombre, clave -> new LinkedHashMap<>());
    Candidato candidato = candidatos.computeIfAbsent(id, Candidato::new)
        .combina(esPrincipal(fila), Boolean.parseBoolean(valor(fila, "escritor")), enlacesDe(valor(fila, "enlaces")));
    anadePais(candidato.nacionalidades(), valor(fila, "nacionalidadLabel"));
    anadePais(candidato.paisesNacimiento(), valor(fila, "paisNacimientoLabel"));
    candidatos.put(id, candidato);
  }

  /**
   * Indica si la fila coincide con la etiqueta, no con un alias, en uno de los
   * idiomas principales.
   */
  private static boolean esPrincipal(JsonNode fila) {
    return "1".equals(valor(fila, "principal"));
  }

  private static void anadePais(SortedSet<String> paises,
      String etiqueta) {
    String pais = limpiaPais(etiqueta);
    if (pais != null) {
      paises.add(pais);
    }
  }

  /**
   * Limpia la etiqueta de un país o un continente. Quita las comas, que separan
   * los países de un autor (Reino de los Serbios, Croatas y Eslovenos), y
   * descarta lo que no es una etiqueta: el identificador, que Wikidata devuelve
   * si no hay etiqueta en ningún idioma, o la URL de un valor desconocido.
   *
   * @param etiqueta etiqueta de Wikidata
   * @return etiqueta limpia, o nula si no es una etiqueta
   */
  static String limpiaPais(String etiqueta) {
    String limpia = etiqueta.replace(",", "")
        .replaceAll("\\s+", " ")
        .strip();
    if (limpia.isEmpty() || limpia.startsWith("http") || ID_WIKIDATA.matcher(limpia)
        .matches()) {
      return null;
    }
    return limpia;
  }

  private static String valor(JsonNode fila,
      String variable) {
    return fila.path(variable)
        .path("value")
        .asString("");
  }

  private static int enlacesDe(String valor) {
    try {
      return valor.isBlank() ? 0 : Integer.parseInt(valor.strip());
    } catch (NumberFormatException e) {
      // Un número de artículos ilegible cuenta como si no tuviera
      return 0;
    }
  }

  private static String idDe(String uri) {
    return uri.substring(uri.lastIndexOf('/') + 1);
  }

  /**
   * Decide el país de un nombre a partir de las personas que lo llevan: si alguna
   * coincide con la etiqueta en un idioma principal, solo cuentan esas, y los
   * alias y los otros idiomas solo se usan si no hay ninguna; entre ellas, si
   * alguna es escritora, solo cuentan las escritoras; con una sola, su país; con
   * varias, la que tiene muchos más artículos que las demás o, si no la hay, el
   * nombre es ambiguo.
   */
  private static ResultadoPais resuelve(Collection<Candidato> candidatos) {
    List<Candidato> validos = preferidos(preferidos(List.copyOf(candidatos), Candidato::principal), Candidato::escritor);
    if (validos.isEmpty()) {
      return new ResultadoPais(null, null, EstadoPaisAutor.NO_ENCONTRADO);
    }
    Candidato candidato = validos.size() == 1 ? validos.get(0) : dominante(validos);
    if (candidato == null) {
      return new ResultadoPais(null, null, EstadoPaisAutor.AMBIGUO);
    }
    SortedSet<String> paises = candidato.paises();
    return paises.isEmpty() ? new ResultadoPais(candidato.id(), null, EstadoPaisAutor.NO_ENCONTRADO)
        : new ResultadoPais(candidato.id(), String.join(Pais.SEPARADOR, paises), EstadoPaisAutor.ENCONTRADO);
  }

  private static List<Candidato> preferidos(List<Candidato> candidatos,
      Predicate<Candidato> preferencia) {
    List<Candidato> preferidos = candidatos.stream()
        .filter(preferencia)
        .toList();
    return preferidos.isEmpty() ? candidatos : preferidos;
  }

  /**
   * Busca, entre varios homónimos, el que tiene muchos más artículos en las
   * Wikipedias que el siguiente.
   *
   * @param candidatos homónimos, al menos dos
   * @return el candidato dominante, o nulo si no lo hay
   */
  private static Candidato dominante(List<Candidato> candidatos) {
    List<Candidato> porEnlaces = candidatos.stream()
        .sorted(Comparator.comparingInt(Candidato::enlaces)
            .reversed())
        .toList();
    Candidato primero = porEnlaces.get(0);
    int segundo = porEnlaces.get(1)
        .enlaces();
    return primero.enlaces() >= MINIMO_ENLACES_DOMINANTE && primero.enlaces() >= FACTOR_DOMINANTE * segundo ? primero : null;
  }
}
