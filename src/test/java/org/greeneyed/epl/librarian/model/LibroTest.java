package org.greeneyed.epl.librarian.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests unitaris del model {@link Libro}.
 */
class LibroTest {

  @ParameterizedTest
  @CsvSource({ "'  Àngel Guimerà ', angel guimera", "'ÑANDÚ', nandu", "'Garcia', garcia", "'Çà et là', ca et la" })
  void flattenToAscii_textAmbAccentsIEspais_retornaTextNormalitzat(String entrada,
      String esperat) {
    assertThat(Libro.flattenToAscii(entrada)).as("El text s'hauria de normalitzar a ASCII en minúscules")
        .isEqualTo(esperat);
  }

  @Test
  void flattenToAscii_textNul_retornaNul() {
    assertThat(Libro.flattenToAscii(null)).as("Un text nul s'hauria de mantenir nul")
        .isNull();
  }

  @Test
  void tituloComparable_titolAmbPuntuacio_eliminaPuntsParentesisGuionsIEspais() {
    assertThat(Libro.tituloComparable("El Señor (de los) Ani-llos.")).as("El títol comparable no hauria de contenir separadors")
        .isEqualTo("elsenordelosanillos");
  }

  @Test
  void getListaAutores_diversosAutors_separaPerAmpersand() {
    Libro libro = new Libro();
    libro.setAutor("Terry Pratchett & Neil Gaiman");

    assertThat(libro.getListaAutores()).as("Els autors s'haurien de separar per ' & '")
        .containsExactly("Terry Pratchett", "Neil Gaiman");
  }

  @Test
  void getListaAutoresNormalizados_autorsAmbAccents_retornaAutorsNormalitzats() {
    Libro libro = new Libro();
    libro.setAutor("José Zorrilla & Àngel Guimerà");

    assertThat(libro.getListaAutoresNormalizados()).as("Els autors s'haurien de normalitzar")
        .containsExactly("jose zorrilla", "angel guimera");
  }

  @Test
  void getListasDerivadas_campsNuls_retornaLlistesBuides() {
    Libro libro = new Libro();

    assertThat(libro.getListaAutores()).as("Sense autor, la llista d'autors ha de ser buida")
        .isEmpty();
    assertThat(libro.getListaAutoresNormalizados()).as("Sense autor, la llista normalitzada ha de ser buida")
        .isEmpty();
    assertThat(libro.getListaGeneros()).as("Sense gèneres, la llista de gèneres ha de ser buida")
        .isEmpty();
    assertThat(libro.getListaGenerosNormalizados()).as("Sense gèneres, la llista normalitzada ha de ser buida")
        .isEmpty();
    assertThat(libro.getListaMagnetIds()).as("Sense magnet, la llista de magnets ha de ser buida")
        .isEmpty();
    assertThat(libro.getGeneroNormalizado()).as("Sense gèneres, el gènere normalitzat ha de ser nul")
        .isNull();
  }

  @Test
  void getListaGeneros_generesSeparatsPerComa_retornaCadaGenere() {
    Libro libro = new Libro();
    libro.setGeneros("Ficción,Novela");

    assertThat(libro.getListaGeneros()).as("Els gèneres s'haurien de separar per comes")
        .containsExactly("Ficción", "Novela");
    assertThat(libro.getListaGenerosNormalizados()).as("Els gèneres normalitzats no haurien de tenir accents")
        .containsExactly("ficcion", "novela");
    assertThat(libro.getGeneroNormalizado()).as("El gènere normalitzat ha d'eliminar les comes")
        .isEqualTo("ficcionnovela");
  }

  @Test
  void getListaMagnetIds_magnetsSeparatsPerComaIEspai_retornaCadaMagnet() {
    Libro libro = new Libro();
    libro.setMagnetId("abc, def");

    assertThat(libro.getListaMagnetIds()).as("Els magnets s'haurien de separar per ', '")
        .containsExactly("abc", "def");
  }

  @Test
  void getColeccionCompleta_ambColleccioIVolum_retornaColleccioAmbVolum() {
    Libro libro = new Libro();
    libro.setColeccion("Mundodisco");
    libro.setVolumen(new BigDecimal("3"));

    assertThat(libro.getColeccionCompleta()).as("La col·lecció completa ha d'incloure el volum entre claudàtors")
        .isEqualTo("Mundodisco [3]");
  }

  @Test
  void getColeccionCompleta_ambColleccioSenseVolum_retornaNomesColleccio() {
    Libro libro = new Libro();
    libro.setColeccion("Mundodisco");

    assertThat(libro.getColeccionCompleta()).as("Sense volum, només s'ha de retornar la col·lecció")
        .isEqualTo("Mundodisco");
  }

  @Test
  void getColeccionCompleta_senseColleccio_retornaNul() {
    Libro libro = new Libro();
    libro.setVolumen(BigDecimal.ONE);

    assertThat(libro.getColeccionCompleta()).as("Sense col·lecció, el resultat ha de ser nul")
        .isNull();
  }

  @Test
  void equals_mateixIdDiferentTitol_sonIguals() {
    Libro primer = new Libro();
    primer.setId(1);
    primer.setTitulo("A");
    Libro segon = new Libro();
    segon.setId(1);
    segon.setTitulo("B");

    assertThat(primer).as("La igualtat de llibres només depèn de l'identificador")
        .isEqualTo(segon)
        .hasSameHashCodeAs(segon);
  }
}
