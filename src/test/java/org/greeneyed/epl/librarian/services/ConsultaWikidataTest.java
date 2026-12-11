package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.hc.core5.http.message.BasicHeader;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.ResultadoPais;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * Tests unitarios de {@link ConsultaWikidata}: construcción de la consulta e
 * interpretación de respuestas de Wikidata simuladas.
 */
class ConsultaWikidataTest {

  private final ConsultaWikidata consulta = new ConsultaWikidata(JsonMapper.builder()
      .build());

  /**
   * Fila de la respuesta SPARQL: nombre buscado, identificador, si es escritor,
   * nacionalidad y país de nacimiento (nulos si no tiene).
   */
  private static String fila(String nombre,
      String id,
      boolean escritor,
      String nacionalidad,
      String paisNacimiento) {
    StringBuilder json = new StringBuilder("{\"nombre\":{\"type\":\"literal\",\"xml:lang\":\"es\",\"value\":\"").append(nombre)
        .append("\"},\"autor\":{\"type\":\"uri\",\"value\":\"http://www.wikidata.org/entity/")
        .append(id)
        .append("\"},\"principal\":{\"type\":\"literal\",\"value\":\"1\"},\"escritor\":{\"type\":\"literal\",\"value\":\"")
        .append(escritor)
        .append("\"}");
    if (nacionalidad != null) {
      json.append(",\"nacionalidadLabel\":{\"type\":\"literal\",\"value\":\"")
          .append(nacionalidad)
          .append("\"}");
    }
    if (paisNacimiento != null) {
      json.append(",\"paisNacimientoLabel\":{\"type\":\"literal\",\"value\":\"")
          .append(paisNacimiento)
          .append("\"}");
    }
    return json.append('}')
        .toString();
  }

  /** Fila de la respuesta SPARQL con el número de artículos en Wikipedia. */
  private static String fila(String nombre,
      String id,
      boolean escritor,
      int enlaces,
      String nacionalidad) {
    String sinEnlaces = fila(nombre, id, escritor, nacionalidad, null);
    return sinEnlaces.substring(0, sinEnlaces.length() - 1)
        + ",\"enlaces\":{\"datatype\":\"http://www.w3.org/2001/XMLSchema#integer\",\"type\":\"literal\",\"value\":\"" + enlaces + "\"}}";
  }

  private static String respuesta(String... filas) {
    return "{\"head\":{\"vars\":[]},\"results\":{\"bindings\":[" + Stream.of(filas)
        .collect(Collectors.joining(",")) + "]}}";
  }

  private ResultadoPais interpretaUno(String nombre,
      String... filas) throws IOException {
    return consulta.interpreta(respuesta(filas), List.of(nombre))
        .get(nombre);
  }

  @Test
  void construyeConsulta_variosNombres_buscaCadaNombreEnCadaIdiomaSinRepetidos() {
    String sparql = ConsultaWikidata.construyeConsulta(List.of("Isaac Asimov", "Mercè Rodoreda", "Isaac Asimov"));

    assertThat(sparql).as("Cada nombre en castellano, por defecto e inglés")
        .contains("\"Isaac Asimov\"@es \"Isaac Asimov\"@mul \"Isaac Asimov\"@en")
        .contains("\"Mercè Rodoreda\"@es");
    assertThat(sparql.split("\"Isaac Asimov\"@es", -1)).as("Los nombres repetidos se buscan una vez")
        .hasSize(2);
  }

  @Test
  void construyeConsulta_nombreConVariantes_buscaCadaVarianteEnEtiquetasYAlias() {
    String sparql = ConsultaWikidata.construyeConsulta(List.of("Braulio Foz y Burges"));

    assertThat(sparql).as("Nombre completo y sin el segundo apellido, en otros idiomas y en los alias")
        .contains("\"Braulio Foz y Burges\"@ca")
        .contains("\"Braulio Foz\"@es")
        .contains("skos:altLabel");
  }

  /**
   * Fila de la respuesta SPARQL de un alias, o de una etiqueta en otro idioma.
   */
  private static String filaSecundaria(String nombre,
      String id,
      boolean escritor,
      String nacionalidad) {
    return fila(nombre, id, escritor, nacionalidad, null).replace("\"principal\":{\"type\":\"literal\",\"value\":\"1\"}",
        "\"principal\":{\"type\":\"literal\",\"value\":\"0\"}");
  }

  @Test
  void interpreta_escritorPorEtiquetaYOtroPorAlias_prefiereLaEtiqueta() throws IOException {
    ResultadoPais resultado = interpretaUno("John Smith", fila("John Smith", "Q1", true, "Reino Unido", null),
        filaSecundaria("John Smith", "Q2", true, "Canadá"));

    assertThat(resultado).as("La etiqueta principal identifica mejor que un alias")
        .isEqualTo(new ResultadoPais("Q1", "Reino Unido", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_soloAliasDeEscritor_loEncuentra() throws IOException {
    ResultadoPais resultado = interpretaUno("Zygmunt Miloszewski", filaSecundaria("Zygmunt Miloszewski", "Q9", true, "Polonia"));

    assertThat(resultado).as("Encontrado por un alias")
        .isEqualTo(new ResultadoPais("Q9", "Polonia", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_etiquetaNoEscritorYAliasEscritor_prefiereLaEtiqueta() throws IOException {
    ResultadoPais resultado = interpretaUno("Alex George", fila("Alex George", "Q5", false, null, null),
        filaSecundaria("Alex George", "Q9", true, "Australia"));

    assertThat(resultado).as("Los alias solo cuentan si nadie tiene esa etiqueta")
        .isEqualTo(new ResultadoPais("Q5", null, EstadoPaisAutor.NO_ENCONTRADO));
  }

  @Test
  void interpreta_etiquetaEnOtroIdioma_loEncuentra() throws IOException {
    ResultadoPais resultado = interpretaUno("Antoni Olivé", filaSecundaria("Antoni Olivé", "Q7", true, "España"));

    assertThat(resultado.estado()).as("Etiqueta en catalán")
        .isEqualTo(EstadoPaisAutor.ENCONTRADO);
  }

  @Test
  void interpreta_sinSegundoApellidoNoEscritor_noLoUsa() throws IOException {
    ResultadoPais resultado = interpretaUno("Pablo Tapias y Cantos", fila("Pablo Tapias", "Q3", false, "España", null));

    assertThat(resultado.estado()).as("Una variante parcial solo vale si es escritor")
        .isEqualTo(EstadoPaisAutor.NO_ENCONTRADO);
  }

  @Test
  void interpreta_sinSegundoApellidoEscritor_loEncuentra() throws IOException {
    ResultadoPais resultado = interpretaUno("Braulio Foz y Burges", fila("Braulio Foz", "Q4", true, "España", null));

    assertThat(resultado).as("Encontrada sin el segundo apellido")
        .isEqualTo(new ResultadoPais("Q4", "España", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_nombreCompletoYParcial_usaElCompleto() throws IOException {
    ResultadoPais resultado = interpretaUno("Braulio Foz y Burges", fila("Braulio Foz y Burges", "Q4", true, "España", null),
        fila("Braulio Foz", "Q8", true, "México", null));

    assertThat(resultado.idWikidata()).as("La variante más fiable manda")
        .isEqualTo("Q4");
  }

  @Test
  void literal_comillasYBarras_lasEscapaParaNoAlterarLaConsulta() {
    assertThat(ConsultaWikidata.literal("Autor \"raro\" \\ } SELECT")).as("Comillas y barras escapadas")
        .isEqualTo("\"Autor \\\"raro\\\" \\\\ } SELECT\"");
  }

  @Test
  void literal_caracteresDeControl_escapaSaltosYQuitaElResto() {
    assertThat(ConsultaWikidata.literal("a\nb\tc\u0000d")).as("Saltos escapados y otros caracteres de control eliminados")
        .isEqualTo("\"a\\nb\\tcd\"");
  }

  @Test
  void interpreta_unicoEscritorConVariasNacionalidades_devuelvePaisesOrdenados() throws IOException {
    ResultadoPais resultado = interpretaUno("Isaac Asimov", fila("Isaac Asimov", "Q34981", true, "Estados Unidos", "Rusia"),
        fila("Isaac Asimov", "Q34981", true, "Rusia Soviética", "Rusia"));

    assertThat(resultado).as("Nacionalidades ordenadas y separadas por comas")
        .isEqualTo(new ResultadoPais("Q34981", "Estados Unidos, Rusia Soviética", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_sinNacionalidad_usaElPaisDeNacimiento() throws IOException {
    ResultadoPais resultado = interpretaUno("Mercè Rodoreda", fila("Mercè Rodoreda", "Q234663", true, null, "España"));

    assertThat(resultado).as("Sin nacionalidad se usa el país de nacimiento")
        .isEqualTo(new ResultadoPais("Q234663", "España", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_homonimoUnoEscritor_eligeAlEscritor() throws IOException {
    ResultadoPais resultado = interpretaUno("Terry Pratchett", fila("Terry Pratchett", "Q46248", true, "Reino Unido", null),
        fila("Terry Pratchett", "Q999", false, "Canadá", null));

    assertThat(resultado).as("Entre homónimos cuenta el escritor")
        .isEqualTo(new ResultadoPais("Q46248", "Reino Unido", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_variosEscritoresConElMismoNombre_devuelveAmbiguo() throws IOException {
    ResultadoPais resultado = interpretaUno("John Smith", fila("John Smith", "Q1", true, "Reino Unido", null),
        fila("John Smith", "Q2", true, "Estados Unidos", null));

    assertThat(resultado).as("Varios escritores con el mismo nombre")
        .isEqualTo(new ResultadoPais(null, null, EstadoPaisAutor.AMBIGUO));
  }

  @Test
  void interpreta_homonimoConMuchosMasArticulos_eligeAlMasConocido() throws IOException {
    ResultadoPais resultado = interpretaUno("Georg Büchner", fila("Georg Büchner", "Q154014", true, 75, "Hesse-Darmstadt"),
        fila("Georg Büchner", "Q1503874", true, 1, "Alemania"));

    assertThat(resultado).as("El homónimo con muchos más artículos es el autor")
        .isEqualTo(new ResultadoPais("Q154014", "Hesse-Darmstadt", EstadoPaisAutor.ENCONTRADO));
  }

  @Test
  void interpreta_homonimosConArticulosParecidos_devuelveAmbiguo() throws IOException {
    ResultadoPais resultado = interpretaUno("John Toland", fila("John Toland", "Q335820", true, 45, "Reino de Irlanda"),
        fila("John Toland", "Q1246921", true, 18, "Estados Unidos"));

    assertThat(resultado.estado()).as("Ninguno tiene el triple de artículos que el otro")
        .isEqualTo(EstadoPaisAutor.AMBIGUO);
  }

  @Test
  void interpreta_homonimoDominanteConPocosArticulos_devuelveAmbiguo() throws IOException {
    ResultadoPais resultado = interpretaUno("Ana López", fila("Ana López", "Q1", true, 4, "España"), fila("Ana López", "Q2", true, 0, "México"));

    assertThat(resultado.estado()).as("Con menos del mínimo de artículos no se elige")
        .isEqualTo(EstadoPaisAutor.AMBIGUO);
  }

  @Test
  void interpreta_variasPersonasNingunaEscritora_devuelveAmbiguo() throws IOException {
    ResultadoPais resultado = interpretaUno("Ana López", fila("Ana López", "Q1", false, "España", null),
        fila("Ana López", "Q2", false, "México", null));

    assertThat(resultado.estado()).as("Varias personas sin ser escritoras")
        .isEqualTo(EstadoPaisAutor.AMBIGUO);
  }

  @Test
  void interpreta_sinResultados_devuelveNoEncontradoParaCadaNombre() throws IOException {
    Map<String, ResultadoPais> resultados = consulta.interpreta(respuesta(), List.of("Autor desconocido", "Otro"));

    assertThat(resultados).as("Cada nombre buscado tiene resultado")
        .containsOnlyKeys("Autor desconocido", "Otro")
        .allSatisfy((nombre,
            resultado) -> assertThat(resultado.estado()).isEqualTo(EstadoPaisAutor.NO_ENCONTRADO));
  }

  @Test
  void interpreta_personaSinPais_devuelveNoEncontradoConSuIdentificador() throws IOException {
    ResultadoPais resultado = interpretaUno("Autor sin país", fila("Autor sin país", "Q77", true, null, null));

    assertThat(resultado).as("Se guarda el identificador aunque no tenga país")
        .isEqualTo(new ResultadoPais("Q77", null, EstadoPaisAutor.NO_ENCONTRADO));
  }

  @Test
  void interpreta_paisSinEtiqueta_ignoraElIdentificadorDelPais() throws IOException {
    ResultadoPais resultado = interpretaUno("Autor", fila("Autor", "Q77", true, "Q12345", "Francia"));

    assertThat(resultado.pais()).as("Una nacionalidad sin etiqueta no es un país: se usa el de nacimiento")
        .isEqualTo("Francia");
  }

  @Test
  void interpreta_jsonIncorrecto_lanzaIOException() {
    List<String> nombres = List.of("Autor");

    assertThatThrownBy(() -> consulta.interpreta("<html>error</html>", nombres)).as("Una respuesta que no es JSON")
        .isInstanceOf(IOException.class);
  }

  @Test
  void esperaPedida_cabeceraEnSegundos_devuelveEsaEspera() {
    assertThat(ConsultaWikidata.esperaPedida(new BasicHeader("Retry-After", " 30 "))).as("Retry-After en segundos")
        .isEqualTo(Duration.ofSeconds(30));
  }

  @Test
  void esperaPedida_sinCabeceraOFecha_devuelveEsperaPorDefecto() {
    assertThat(ConsultaWikidata.esperaPedida(null)).as("Sin cabecera")
        .isEqualTo(Duration.ofSeconds(60));
    assertThat(ConsultaWikidata.esperaPedida(new BasicHeader("Retry-After", "Wed, 21 Oct 2026 07:28:00 GMT"))).as("Retry-After con fecha")
        .isEqualTo(Duration.ofSeconds(60));
  }

  @Test
  void buscaPaises_sinNombres_noConsultaWikidata() throws IOException {
    assertThat(consulta.buscaPaises(List.of())).as("Sin nombres no hay consulta ni resultados")
        .isEmpty();
  }

  /** Fila de la respuesta de la consulta de continentes. */
  private static String filaContinente(String pais,
      boolean directo,
      String continente) {
    return "{\"paisLabel\":{\"type\":\"literal\",\"value\":\"" + pais + "\"},\"directo\":{\"type\":\"literal\",\"value\":\"" + directo
        + "\"},\"continenteLabel\":{\"type\":\"literal\",\"value\":\"" + continente + "\"}}";
  }

  @Test
  void construyeConsulta_cualquierNombre_excluyeApatridaComoNacionalidad() {
    assertThat(ConsultaWikidata.construyeConsulta(List.of("Hannah Arendt"))).as("Apátrida no es un país")
        .contains("FILTER(?nacionalidad != wd:Q223050)");
  }

  @Test
  void limpiaPais_etiquetaConComas_quitaLasComas() {
    assertThat(ConsultaWikidata.limpiaPais(" Reino de los Serbios, Croatas y Eslovenos ")).as("Las comas separan los países de un autor")
        .isEqualTo("Reino de los Serbios Croatas y Eslovenos");
  }

  @Test
  void limpiaPais_valorDesconocidoOIdentificador_devuelveNulo() {
    assertThat(ConsultaWikidata.limpiaPais("http://www.wikidata.org/.well-known/genid/869943ae")).as("Valor desconocido de Wikidata")
        .isNull();
    assertThat(ConsultaWikidata.limpiaPais("Q12345")).as("Identificador sin etiqueta")
        .isNull();
    assertThat(ConsultaWikidata.limpiaPais(" ")).as("Vacío")
        .isNull();
  }

  @Test
  void interpreta_nacionalidadDesconocida_noLaIncluyeComoPais() throws IOException {
    ResultadoPais resultado = interpretaUno("Longino", fila("Longino", "Q744540", true, "http://www.wikidata.org/.well-known/genid/54dc", null));

    assertThat(resultado).as("Un valor desconocido no es un país")
        .isEqualTo(new ResultadoPais("Q744540", null, EstadoPaisAutor.NO_ENCONTRADO));
  }

  @Test
  void interpretaContinentes_paisConContinenteYCapital_prefiereElDelPais() throws IOException {
    Map<String, SortedSet<String>> continentes = consulta.interpretaContinentes(respuesta(filaContinente("Francia", true, "Europa"),
        filaContinente("Francia", false, "América del Norte"), filaContinente("Imperio alemán", false, "Europa")));

    assertThat(continentes).as("El continente del país antes que el de su capital, que solo se usa si no tiene")
        .containsOnlyKeys("Francia", "Imperio alemán")
        .containsEntry("Francia", new TreeSet<>(Set.of("Europa")))
        .containsEntry("Imperio alemán", new TreeSet<>(Set.of("Europa")));
  }

  @Test
  void interpretaContinentes_continentesCompuestos_losReparteEntreLosHabituales() throws IOException {
    Map<String, SortedSet<String>> continentes = consulta
        .interpretaContinentes(respuesta(filaContinente("Rusia", true, "Eurasia"), filaContinente("Rusia", true, "Europa"),
            filaContinente("Fiyi", true, "Oceanía insular"), filaContinente("Guatemala", true, "América Central")));

    assertThat(continentes).as("Eurasia, Oceanía insular y América Central se reparten entre los continentes habituales")
        .containsEntry("Rusia", new TreeSet<>(Set.of("Asia", "Europa")))
        .containsEntry("Fiyi", new TreeSet<>(Set.of("Oceanía")))
        .containsEntry("Guatemala", new TreeSet<>(Set.of("América del Norte")));
  }

  @Test
  void interpretaContinentes_paisConComas_usaElNombreLimpio() throws IOException {
    Map<String, SortedSet<String>> continentes = consulta
        .interpretaContinentes(respuesta(filaContinente("Reino de los Serbios, Croatas y Eslovenos", false, "Europa")));

    assertThat(continentes).as("El país se identifica igual que en el país de los autores")
        .containsOnlyKeys("Reino de los Serbios Croatas y Eslovenos");
  }

  @Test
  void buscaContinentes_sinIdentificadoresValidos_noConsultaWikidata() throws IOException {
    assertThat(consulta.buscaContinentes(Arrays.asList(null, "", "Q1 } DROP", "wd:Q2"))).as("Solo se aceptan identificadores Q con dígitos")
        .isEmpty();
  }
}
