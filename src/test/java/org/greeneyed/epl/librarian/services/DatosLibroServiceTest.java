package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.greeneyed.epl.librarian.model.DatosLibro;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests unitarios de la validación y normalización de los datos propios de los
 * libros.
 */
class DatosLibroServiceTest {

  @Test
  void normaliza_puntuacionCero_quitaPuntuacion() {
    assertThat(DatosLibroService.normaliza(new DatosLibro(0, "notas"))
        .getPuntuacion()).as("Una puntuación 0 equivale a no tener puntuación")
        .isNull();
  }

  @Test
  void normaliza_notasConEspacios_recortaNotasYVaciasPasanANulas() {
    assertThat(DatosLibroService.normaliza(new DatosLibro(3, "  notas  "))
        .getNotas()).as("Las notas se recortan")
        .isEqualTo("notas");
    assertThat(DatosLibroService.normaliza(new DatosLibro(3, "   "))
        .getNotas()).as("Unas notas en blanco no se guardan")
        .isNull();
  }

  @ParameterizedTest
  @ValueSource(ints = { -1, 6, 10 })
  void normaliza_puntuacionFueraDeRango_lanzaExcepcion(int puntuacion) {
    DatosLibro datos = new DatosLibro(puntuacion, null);

    assertThatThrownBy(() -> DatosLibroService.normaliza(datos)).as("La puntuación %d no es válida", puntuacion)
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void normaliza_notasDemasiadoLargas_lanzaExcepcion() {
    DatosLibro datos = new DatosLibro(null, "x".repeat(DatosLibro.LONGITUD_MAXIMA_NOTAS + 1));

    assertThatThrownBy(() -> DatosLibroService.normaliza(datos)).as("Las notas no pueden superar la longitud máxima")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void normaliza_datosValidos_devuelveLosMismosDatos() {
    assertThat(DatosLibroService.normaliza(new DatosLibro(5, "x".repeat(DatosLibro.LONGITUD_MAXIMA_NOTAS)))).as("Datos válidos sin cambios")
        .isEqualTo(new DatosLibro(5, "x".repeat(DatosLibro.LONGITUD_MAXIMA_NOTAS)));
  }
}
