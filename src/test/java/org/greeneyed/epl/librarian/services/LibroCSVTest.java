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
 * Tests unitarios de {@link LibroCSV}, {@link UpdateSpec} y del mapeo a
 * {@link Libro}.
 */
class LibroCSVTest {

  @Test
  void getPortada_urlImgur_devuelveIdentificadorImagen() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPortadaCompleta("https://i.imgur.com/AbC123.jpg");

    assertThat(libroCSV.getPortada()).as("De una URL de imgur solo se debería quedar el identificador")
        .isEqualTo("AbC123");
  }

  @Test
  void getPortada_urlNoImgur_devuelveUrlCompleta() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPortadaCompleta("https://example.org/portada.png");

    assertThat(libroCSV.getPortada()).as("Una URL que no es de imgur se debería devolver entera")
        .isEqualTo("https://example.org/portada.png");
  }

  @Test
  void getPortada_sinUrl_devuelveNulo() {
    assertThat(new LibroCSV().getPortada()).as("Sin portada el resultado debe ser nulo")
        .isNull();
  }

  @Test
  void getFechaPublicacion_fechaConPrefijo_devuelveFechaParseada() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("Publicado:25-12-2020");

    assertThat(libroCSV.getFechaPublicacion()).as("La fecha se debería parsear ignorando el prefijo")
        .isEqualTo(LocalDate.of(2020, 12, 25));
  }

  @Test
  void getFechaPublicacion_fechaSinPrefijo_devuelveFechaParseada() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("01-02-2003");

    assertThat(libroCSV.getFechaPublicacion()).as("La fecha sin prefijo se debería parsear")
        .isEqualTo(LocalDate.of(2003, 2, 1));
  }

  @Test
  void getFechaPublicacion_fechaInvalida_devuelveNulo() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("fecha incorrecta");

    assertThat(libroCSV.getFechaPublicacion()).as("Una fecha inválida debe devolver nulo")
        .isNull();
  }

  @Test
  void getFechaPublicacion_fechaVacia_devuelveNulo() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setPublicado("  ");

    assertThat(libroCSV.getFechaPublicacion()).as("Una fecha vacía debe devolver nulo")
        .isNull();
  }

  @Test
  void getColeccion_coleccionEnBlanco_devuelveCadenaVacia() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setColeccion("   ");

    assertThat(libroCSV.getColeccion()).as("Una colección en blanco se debe convertir en cadena vacía")
        .isEmpty();
  }

  @Test
  void isEmpty_segunLibros_devuelveSiEstaVacia() {
    assertThat(UpdateSpec.NO_SPEC.isEmpty()).as("La especificación vacía debe estar vacía")
        .isTrue();
    assertThat(new UpdateSpec(null, null, false).isEmpty()).as("Sin lista de libros debe estar vacía")
        .isTrue();
    assertThat(new UpdateSpec(null, List.of(new LibroCSV()), false).isEmpty()).as("Con libros no debe estar vacía")
        .isFalse();
  }

  @Test
  void getAntiguedad_sinFecha_devuelveAntiguedadMaxima() {
    UpdateSpec updateSpec = new UpdateSpec(null, Collections.emptyList(), false);

    assertThat(updateSpec.getAntiguedad()).as("Sin fecha, la antigüedad debe ser máxima")
        .isEqualTo(Duration.ofHours(Integer.MAX_VALUE));
  }

  @Test
  void getAntiguedad_fechaDeHaceDiezHoras_devuelveDiezHoras() {
    UpdateSpec updateSpec = new UpdateSpec(LocalDateTime.now()
        .minusHours(10)
        .minusMinutes(1), Collections.emptyList(), false);

    assertThat(updateSpec.getAntiguedad()).as("La antigüedad se debe calcular en horas completas")
        .isEqualTo(Duration.ofHours(10));
  }

  @Test
  void from_libroCSVCompleto_mapeaCamposALibro() {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setId(42);
    libroCSV.setTitulo("Título");
    libroCSV.setAutor("Autor");
    libroCSV.setGeneros("Ficción");
    libroCSV.setVolumen(BigDecimal.TEN);
    libroCSV.setIdioma("Español");
    libroCSV.setPublicado("01-02-2003");
    libroCSV.setPortadaCompleta("https://i.imgur.com/xyz.jpg");

    Libro libro = Mappers.getMapper(MapperService.class)
        .from(libroCSV);

    assertThat(libro.getId()).as("El identificador se debe mapear")
        .isEqualTo(42);
    assertThat(libro.getTitulo()).as("El título se debe mapear")
        .isEqualTo("Título");
    assertThat(libro.getColeccion()).as("La colección vacía se debe mapear como cadena vacía")
        .isEmpty();
    assertThat(libro.getFechaPublicacion()).as("La fecha de publicación se debe calcular")
        .isEqualTo(LocalDate.of(2003, 2, 1));
    assertThat(libro.getPortada()).as("La portada se debe reducir al identificador de imgur")
        .isEqualTo("xyz");
    assertThat(libro.getInCalibre()).as("Un libro mapeado no está en Calibre por defecto")
        .isFalse();
    assertThat(libro.getDescartado()).as("Un libro mapeado no está descartado por defecto")
        .isFalse();
  }
}
