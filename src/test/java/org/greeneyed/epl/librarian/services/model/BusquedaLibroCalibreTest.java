package org.greeneyed.epl.librarian.services.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre.LIBRO_CALIBRE_ORDERING;
import org.junit.jupiter.api.Test;

/**
 * Tests unitarios de {@link BusquedaLibroCalibre}.
 */
class BusquedaLibroCalibreTest {

  private static final LibroCalibre GOOD_OMENS = new LibroCalibre(1, "Good Omens", "Terry Pratchett & Neil Gaiman", "Inglés", List.of(3))
      .conEnBiblioteca(true);
  private static final LibroCalibre MIRALL = new LibroCalibre(2, "Mirall trencat", "Mercè Rodoreda", "Catalán", "Narrativa Catalana", BigDecimal.TEN,
      List.of());
  private static final LibroCalibre MIRALL_2 = new LibroCalibre(4, "Altre volum", "Mercè Rodoreda", "Catalán", "Narrativa Catalana", BigDecimal.ONE,
      List.of());
  private static final LibroCalibre SIN_DATOS = new LibroCalibre(3, null, null, null, null);

  private static BusquedaLibroCalibre busqueda(LIBRO_CALIBRE_ORDERING orden,
      boolean reversed,
      String filtroAutor,
      String filtroIdioma) {
    return new BusquedaLibroCalibre(1, 10, orden, reversed, null, null, filtroAutor, filtroIdioma, false);
  }

  private static List<Integer> aplica(BusquedaLibroCalibre busqueda) {
    return List.of(GOOD_OMENS, MIRALL, MIRALL_2, SIN_DATOS)
        .stream()
        .filter(busqueda.getFiltro())
        .sorted(busqueda.getComparador())
        .map(LibroCalibre::getIdCalibre)
        .toList();
  }

  @Test
  void getFiltro_filtroAutorSinAcentos_encuentraAutorConAcentos() {
    assertThat(aplica(busqueda(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, "merce", null))).as("El filtro de autor debe ignorar acentos")
        .containsExactly(4, 2);
  }

  @Test
  void getFiltro_filtroIdioma_devuelveSoloLibrosDelIdioma() {
    assertThat(aplica(busqueda(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, "ingl"))).as("Solo deben quedar los libros en inglés")
        .containsExactly(1);
  }

  @Test
  void getFiltro_sinFiltros_devuelveTodosIncluidosLosLibrosSinDatos() {
    assertThat(aplica(busqueda(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null))).as("Sin filtros no se debe excluir ningún libro")
        .containsExactly(3, 4, 1, 2);
  }

  @Test
  void getFiltro_soloNoEnBiblioteca_excluyeLibrosDeLaBiblioteca() {
    BusquedaLibroCalibre busqueda = new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, true);

    assertThat(aplica(busqueda)).as("Los libros presentes en la biblioteca no deben aparecer")
        .containsExactly(3, 4, 2);
  }

  @Test
  void getComparador_ordenPorIdiomaDescendente_ordenaPorIdiomaInverso() {
    assertThat(aplica(busqueda(LIBRO_CALIBRE_ORDERING.POR_IDIOMA, true, null, null))).as("Orden descendente por idioma")
        .containsExactly(1, 2, 4, 3);
  }

  @Test
  void getFiltro_filtroColeccionSinAcentos_devuelveLibrosDeLaColeccion() {
    BusquedaLibroCalibre busqueda = new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, "narrativa catalana", null, null,
        false);

    assertThat(aplica(busqueda)).as("Solo deben quedar los libros de la colección")
        .containsExactly(4, 2);
  }

  @Test
  void getComparador_ordenPorColeccion_ordenaPorColeccionYVolumenNumerico() {
    assertThat(aplica(busqueda(LIBRO_CALIBRE_ORDERING.POR_COLECCION, false, null, null)))
        .as("Primero los libros sin colección por título y después los de la colección por volumen numérico")
        .containsExactly(3, 1, 4, 2);
  }

  @Test
  void getColeccionCompleta_conVolumen_devuelveColeccionYVolumenEntreCorchetes() {
    assertThat(MIRALL.getColeccionCompleta()).as("Formato de colección igual que en la biblioteca de EPL")
        .isEqualTo("Narrativa Catalana [10]");
    assertThat(GOOD_OMENS.getColeccionCompleta()).as("Sin colección no hay colección completa")
        .isNull();
  }
}
