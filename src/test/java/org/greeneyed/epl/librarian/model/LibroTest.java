package org.greeneyed.epl.librarian.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests unitarios del modelo {@link Libro}.
 */
class LibroTest {

  @ParameterizedTest
  @CsvSource({ "'  Àngel Guimerà ', angel guimera", "'ÑANDÚ', nandu", "'Garcia', garcia", "'Çà et là', ca et la" })
  void flattenToAscii_textoConAcentosYEspacios_devuelveTextoNormalizado(String entrada,
      String esperado) {
    assertThat(Libro.flattenToAscii(entrada)).as("El texto se debería normalizar a ASCII en minúsculas")
        .isEqualTo(esperado);
  }

  @Test
  void flattenToAscii_textoNulo_devuelveNulo() {
    assertThat(Libro.flattenToAscii(null)).as("Un texto nulo se debería mantener nulo")
        .isNull();
  }

  @Test
  void tituloComparable_tituloConPuntuacion_eliminaPuntosParentesisGuionesYEspacios() {
    assertThat(Libro.tituloComparable("El Señor (de los) Ani-llos.")).as("El título comparable no debería contener separadores")
        .isEqualTo("elsenordelosanillos");
  }

  @Test
  void getListaAutores_variosAutores_separaPorAmpersand() {
    Libro libro = new Libro();
    libro.setAutor("Terry Pratchett & Neil Gaiman");

    assertThat(libro.getListaAutores()).as("Los autores se deberían separar por ' & '")
        .containsExactly("Terry Pratchett", "Neil Gaiman");
  }

  @Test
  void getListaAutoresNormalizados_autoresConAcentos_devuelveAutoresNormalizados() {
    Libro libro = new Libro();
    libro.setAutor("José Zorrilla & Àngel Guimerà");

    assertThat(libro.getListaAutoresNormalizados()).as("Los autores se deberían normalizar")
        .containsExactly("jose zorrilla", "angel guimera");
  }

  @Test
  void getListasDerivadas_camposNulos_devuelveListasVacias() {
    Libro libro = new Libro();

    assertThat(libro.getListaAutores()).as("Sin autor, la lista de autores debe estar vacía")
        .isEmpty();
    assertThat(libro.getListaAutoresNormalizados()).as("Sin autor, la lista normalizada debe estar vacía")
        .isEmpty();
    assertThat(libro.getListaGeneros()).as("Sin géneros, la lista de géneros debe estar vacía")
        .isEmpty();
    assertThat(libro.getListaGenerosNormalizados()).as("Sin géneros, la lista normalizada debe estar vacía")
        .isEmpty();
    assertThat(libro.getListaMagnetIds()).as("Sin magnet, la lista de magnets debe estar vacía")
        .isEmpty();
  }

  @Test
  void getListaGeneros_generosSeparadosPorComa_devuelveCadaGenero() {
    Libro libro = new Libro();
    libro.setGeneros("Ficción,Novela");

    assertThat(libro.getListaGeneros()).as("Los géneros se deberían separar por comas")
        .containsExactly("Ficción", "Novela");
    assertThat(libro.getListaGenerosNormalizados()).as("Los géneros normalizados no deberían tener acentos")
        .containsExactly("ficcion", "novela");
  }

  @Test
  void getListaMagnetIds_magnetsSeparadosPorComaYEspacio_devuelveCadaMagnet() {
    Libro libro = new Libro();
    libro.setMagnetId("abc, def");

    assertThat(libro.getListaMagnetIds()).as("Los magnets se deberían separar por ', '")
        .containsExactly("abc", "def");
  }

  @Test
  void getColeccionCompleta_conColeccionYVolumen_devuelveColeccionConVolumen() {
    Libro libro = new Libro();
    libro.setColeccion("Mundodisco");
    libro.setVolumen(new BigDecimal("3"));

    assertThat(libro.getColeccionCompleta()).as("La colección completa debe incluir el volumen entre corchetes")
        .isEqualTo("Mundodisco [3]");
  }

  @Test
  void getColeccionCompleta_conColeccionSinVolumen_devuelveSoloColeccion() {
    Libro libro = new Libro();
    libro.setColeccion("Mundodisco");

    assertThat(libro.getColeccionCompleta()).as("Sin volumen, solo se debe devolver la colección")
        .isEqualTo("Mundodisco");
  }

  @Test
  void getColeccionCompleta_sinColeccion_devuelveNulo() {
    Libro libro = new Libro();
    libro.setVolumen(BigDecimal.ONE);

    assertThat(libro.getColeccionCompleta()).as("Sin colección, el resultado debe ser nulo")
        .isNull();
  }

  @Test
  void equals_mismoIdDistintoTitulo_sonIguales() {
    Libro primero = new Libro();
    primero.setId(1);
    primero.setTitulo("A");
    Libro segundo = new Libro();
    segundo.setId(1);
    segundo.setTitulo("B");

    assertThat(primero).as("La igualdad de libros solo depende del identificador")
        .isEqualTo(segundo)
        .hasSameHashCodeAs(segundo);
  }
}
