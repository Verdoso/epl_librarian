package org.greeneyed.epl.librarian.services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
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
 * Un nombre se asocia a las personas (P31 = Q5) cuya etiqueta en castellano, en
 * el valor por defecto o en inglés coincide exactamente con él. Si alguna de
 * ellas es escritora (P106), solo se tienen en cuenta las escritoras. El país
 * es el de nacionalidad (P27) o, si no tiene, el del lugar de nacimiento (P19,
 * P17). Entre varias personas con el mismo nombre se elige la que tiene muchos
 * más artículos en las distintas Wikipedias que las demás.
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
  private static final List<String> IDIOMAS = List.of("es", "mul", "en");
  private static final Pattern ID_WIKIDATA = Pattern.compile("^Q\\d+$");
  private static final String SEPARADOR_PAISES = ", ";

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
  private static final String OCUPACIONES_ESCRITOR = "wd:Q36180 wd:Q482980 wd:Q6625963 wd:Q49757 wd:Q4853732 wd:Q18844224 wd:Q214917 "
      + "wd:Q28389 wd:Q1930187 wd:Q11774202 wd:Q333634 wd:Q201788 wd:Q4964182 wd:Q15949613 wd:Q1607826";

  private static final String CONSULTA = """
      SELECT ?nombre ?autor ?escritor ?enlaces ?nacionalidadLabel ?paisNacimientoLabel WHERE {
        VALUES ?nombre { %s }
        ?autor rdfs:label ?nombre ;
               wdt:P31 wd:Q5 .
        BIND(EXISTS { ?autor wdt:P106 ?ocupacion . VALUES ?ocupacion { %s } } AS ?escritor)
        OPTIONAL { ?autor wikibase:sitelinks ?enlaces . }
        OPTIONAL { ?autor wdt:P27 ?nacionalidad . }
        OPTIONAL { ?autor wdt:P19/wdt:P17 ?paisNacimiento . }
        SERVICE wikibase:label { bd:serviceParam wikibase:language "es,mul,en". }
      }
      """;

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

  /** Persona de Wikidata cuya etiqueta coincide con un nombre. */
  private record Candidato(String id, boolean escritor, int enlaces, SortedSet<String> nacionalidades, SortedSet<String> paisesNacimiento) {
    Candidato(String id) {
      this(id, false, 0, new TreeSet<>(), new TreeSet<>());
    }

    Candidato combina(boolean esEscritor,
        int enlacesFila) {
      return new Candidato(id, escritor || esEscritor, Math.max(enlaces, enlacesFila), nacionalidades, paisesNacimiento);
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
    HttpPost peticion = new HttpPost(URL_SPARQL);
    peticion.setHeader(HttpHeaders.ACCEPT, TIPO_RESPUESTA);
    peticion.setHeader(HttpHeaders.USER_AGENT, AGENTE_USUARIO);
    peticion.setEntity(new UrlEncodedFormEntity(List.of(new BasicNameValuePair("query", construyeConsulta(nombres))), StandardCharsets.UTF_8));
    try (CloseableHttpClient cliente = ClientesHttp.conTiempoMaximo(TIEMPO_MAXIMO_HTTP)) {
      String respuesta = cliente.execute(peticion, ConsultaWikidata::leeRespuesta);
      return interpreta(respuesta, nombres);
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
   * Construye la consulta SPARQL que busca a la vez todos los nombres, en cada
   * uno de los idiomas de las etiquetas.
   *
   * @param nombres nombres de los autores
   * @return consulta SPARQL
   */
  static String construyeConsulta(Collection<String> nombres) {
    String valores = nombres.stream()
        .distinct()
        .flatMap(nombre -> IDIOMAS.stream()
            .map(idioma -> literal(nombre) + "@" + idioma))
        .collect(Collectors.joining(" "));
    return CONSULTA.formatted(valores, OCUPACIONES_ESCRITOR);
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
   * Interpreta la respuesta JSON de la consulta y decide el país de cada nombre.
   *
   * @param json    respuesta de Wikidata en formato SPARQL JSON
   * @param nombres nombres buscados
   * @return resultado para cada nombre buscado
   * @throws IOException si la respuesta no es un JSON válido
   */
  Map<String, ResultadoPais> interpreta(String json,
      Collection<String> nombres) throws IOException {
    Map<String, Map<String, Candidato>> candidatosPorNombre = new HashMap<>();
    try {
      for (JsonNode fila : jsonMapper.readTree(json)
          .path("results")
          .path("bindings")) {
        anadeFila(candidatosPorNombre, fila);
      }
    } catch (JacksonException e) {
      throw new IOException("Respuesta de Wikidata con formato incorrecto", e);
    }
    Map<String, ResultadoPais> resultados = new LinkedHashMap<>();
    nombres.forEach(nombre -> resultados.put(nombre, resuelve(candidatosPorNombre.getOrDefault(nombre, Map.of())
        .values())));
    return resultados;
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
        .combina(Boolean.parseBoolean(valor(fila, "escritor")), enlacesDe(valor(fila, "enlaces")));
    anadePais(candidato.nacionalidades(), valor(fila, "nacionalidadLabel"));
    anadePais(candidato.paisesNacimiento(), valor(fila, "paisNacimientoLabel"));
    candidatos.put(id, candidato);
  }

  private static void anadePais(SortedSet<String> paises,
      String etiqueta) {
    // Sin etiqueta en ningún idioma, Wikidata devuelve el identificador
    if (!etiqueta.isBlank() && !ID_WIKIDATA.matcher(etiqueta)
        .matches()) {
      paises.add(etiqueta.strip());
    }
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
   * es escritora, solo cuentan las escritoras; con una sola, su país; con varias,
   * la que tiene muchos más artículos que las demás o, si no la hay, el nombre es
   * ambiguo.
   */
  private static ResultadoPais resuelve(Collection<Candidato> candidatos) {
    List<Candidato> escritores = candidatos.stream()
        .filter(Candidato::escritor)
        .toList();
    List<Candidato> validos = escritores.isEmpty() ? List.copyOf(candidatos) : escritores;
    if (validos.isEmpty()) {
      return new ResultadoPais(null, null, EstadoPaisAutor.NO_ENCONTRADO);
    }
    Candidato candidato = validos.size() == 1 ? validos.get(0) : dominante(validos);
    if (candidato == null) {
      return new ResultadoPais(null, null, EstadoPaisAutor.AMBIGUO);
    }
    SortedSet<String> paises = candidato.paises();
    return paises.isEmpty() ? new ResultadoPais(candidato.id(), null, EstadoPaisAutor.NO_ENCONTRADO)
        : new ResultadoPais(candidato.id(), String.join(SEPARADOR_PAISES, paises), EstadoPaisAutor.ENCONTRADO);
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
