package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

/**
 * Tests unitaris de {@link LibroCSV}, {@link UpdateSpec} i del mapeig a
 * {@link Libro}.
 */
class LibroCSVTest {

  @Test
  void getPortada_urlImgur_retornaIdentificadorImatge() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPortadaCompleta("https://i.imgur.com/AbC123.jpg");

    assertThat(libroCSV.getPortada()).as("D'una URL d'imgur només s'hauria de quedar l'identificador")
        .isEqualTo("AbC123");
  }

  @Test
  void getPortada_urlNoImgur_retornaUrlCompleta() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPortadaCompleta("https://example.org/portada.png");

    assertThat(libroCSV.getPortada()).as("Una URL que no és d'imgur s'hauria de retornar sencera")
        .isEqualTo("https://example.org/portada.png");
  }

  @Test
  void getPortada_senseUrl_retornaNul() {
    assertThat(new LibroCSV().getPortada()).as("Sense portada el resultat ha de ser nul")
        .isNull();
  }

  @Test
  void getFechaPublicacion_dataAmbPrefix_retornaDataParsejada() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("Publicado:25-12-2020");

    assertThat(libroCSV.getFechaPublicacion()).as("La data s'hauria de parsejar ignorant el prefix")
        .isEqualTo(LocalDate.of(2020, 12, 25));
  }

  @Test
  void getFechaPublicacion_dataSensePrefix_retornaDataParsejada() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("01-02-2003");

    assertThat(libroCSV.getFechaPublicacion()).as("La data sense prefix s'hauria de parsejar")
        .isEqualTo(LocalDate.of(2003, 2, 1));
  }

  @Test
  void getFechaPublicacion_dataInvalida_retornaNul() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("data incorrecta");

    assertThat(libroCSV.getFechaPublicacion()).as("Una data invàlida ha de retornar nul")
        .isNull();
  }

  @Test
  void getFechaPublicacion_dataBuida_retornaNul() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("  ");

    assertThat(libroCSV.getFechaPublicacion()).as("Una data buida ha de retornar nul")
        .isNull();
  }

  @Test
  void getColeccion_colleccioEnBlanc_retornaCadenaBuida() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setColeccion("   ");

    assertThat(libroCSV.getColeccion()).as("Una col·lecció en blanc s'ha de convertir en cadena buida")
        .isEmpty();
  }

  @Test
  void isEmpty_segonsLlibres_retornaSiEsBuit() {
    assertThat(UpdateSpec.NO_SPEC.isEmpty()).as("L'especificació buida ha de ser buida")
        .isTrue();
    assertThat(new UpdateSpec(null, null, false).isEmpty()).as("Sense llista de llibres ha de ser buida")
        .isTrue();
    assertThat(new UpdateSpec(null, List.of(new LibroCSV()), false).isEmpty()).as("Amb llibres no ha de ser buida")
        .isFalse();
  }

  @Test
  void getAntiguedad_senseData_retornaAntiguitatMaxima() {
    UpdateSpec updateSpec = new UpdateSpec(null, Collections.emptyList(), false);

    assertThat(updateSpec.getAntiguedad()).as("Sense data, l'antiguitat ha de ser màxima")
        .isEqualTo(Duration.ofHours(Integer.MAX_VALUE));
  }

  @Test
  void getAntiguedad_dataDeFaDeuHores_retornaDeuHores() {
    UpdateSpec updateSpec = new UpdateSpec(LocalDateTime.now()
        .minusHours(10)
        .minusMinutes(1), Collections.emptyList(), false);

    assertThat(updateSpec.getAntiguedad()).as("L'antiguitat s'ha de calcular en hores completes")
        .isEqualTo(Duration.ofHours(10));
  }

  @Test
  void from_libroCSVComplet_mapejaCampsALibro() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setId(42);
    libroCSV.setTitulo("Títol");
    libroCSV.setAutor("Autor");
    libroCSV.setGeneros("Ficción");
    libroCSV.setVolumen(BigDecimal.TEN);
    libroCSV.setIdioma("Español");
    libroCSV.setPublicado("01-02-2003");
    libroCSV.setPortadaCompleta("https://i.imgur.com/xyz.jpg");

    Libro libro = Mappers.getMapper(MapperService.class)
        .from(libroCSV);

    assertThat(libro.getId()).as("L'identificador s'ha de mapejar")
        .isEqualTo(42);
    assertThat(libro.getTitulo()).as("El títol s'ha de mapejar")
        .isEqualTo("Títol");
    assertThat(libro.getColeccion()).as("La col·lecció buida s'ha de mapejar com a cadena buida")
        .isEmpty();
    assertThat(libro.getFechaPublicacion()).as("La data de publicació s'ha de calcular")
        .isEqualTo(LocalDate.of(2003, 2, 1));
    assertThat(libro.getPortada()).as("La portada s'ha de reduir a l'identificador d'imgur")
        .isEqualTo("xyz");
    assertThat(libro.getInCalibre()).as("Un llibre mapejat no és a Calibre per defecte")
        .isFalse();
    assertThat(libro.getDescartado()).as("Un llibre mapejat no està descartat per defecte")
        .isFalse();
  }
}
