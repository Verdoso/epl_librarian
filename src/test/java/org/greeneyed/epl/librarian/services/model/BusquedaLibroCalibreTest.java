package org.greeneyed.epl.librarian.services.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.greeneyed.epl.librarian.model.DatosLibro;
import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre.LIBRO_CALIBRE_ORDERING;
import org.junit.jupiter.api.Test;

/**
 * Tests unitarios de {@link BusquedaLibroCalibre}.
 */
class BusquedaLibroCalibreTest {

  private static final LibroCalibre GOOD_OMENS = new LibroCalibre(1, "Good Omens", "Terry Pratchett & Neil Gaiman", "Inglés", List.of(3))
      .withEnBiblioteca(true);
  private static final LibroCalibre MIRALL = new LibroCalibre(2, "Mirall trencat", "Mercè Rodoreda", "Catalán", "Narrativa Catalana", BigDecimal.TEN,
      List.of());
  private static final LibroCalibre MIRALL_2 = new LibroCalibre(4, "Altre volum", "Mercè Rodoreda", "Catalán", "Narrativa Catalana", BigDecimal.ONE,
      List.of());
  private static final LibroCalibre SIN_DATOS = new LibroCalibre(3, null, null, null, null);

  private static BusquedaLibroCalibre busqueda(LIBRO_CALIBRE_ORDERING orden,
      boolean reversed,
      String filtroAutor,
      String filtroIdioma) {
    return new BusquedaLibroCalibre(1, 10, orden, reversed, null, null, filtroAutor, filtroIdioma, null, false, false, false, false, false);
  }

  private static List<Integer> aplica(BusquedaLibroCalibre busqueda) {
    return aplica(busqueda, Set.of(), Set.of());
  }

  private static List<Integer> aplica(BusquedaLibroCalibre busqueda,
      Set<String> autoresFavoritos,
      Set<String> idiomasFavoritos) {
    return List.of(GOOD_OMENS, MIRALL, MIRALL_2, SIN_DATOS)
        .stream()
        .filter(busqueda.getFiltro(autoresFavoritos, idiomasFavoritos, Set.of()))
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
    BusquedaLibroCalibre busqueda = new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, true,
        false, false, false, false);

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
        null, false, false, false, false, false);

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

  private static BusquedaLibroCalibre busquedaFavoritos(boolean soloAutoresFavoritos,
      boolean soloIdiomasFavoritos) {
    return new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, false, soloAutoresFavoritos,
        soloIdiomasFavoritos, false, false);
  }

  @Test
  void getFiltro_soloAutoresFavoritos_devuelveLibrosConAlgunAutorFavoritoIgnorandoAcentos() {
    assertThat(aplica(busquedaFavoritos(true, false), Set.of("Neil Gaiman", "Merce Rodoreda"), Set.of()))
        .as("Basta con que uno de los autores sea favorito y los acentos no cuentan")
        .containsExactly(4, 1, 2);
  }

  @Test
  void getFiltro_soloIdiomasFavoritos_devuelveLibrosEnIdiomaFavorito() {
    assertThat(aplica(busquedaFavoritos(false, true), Set.of(), Set.of("Catalán"))).as("Solo deben quedar los libros en catalán")
        .containsExactly(4, 2);
  }

  @Test
  void getFiltro_soloFavoritosSinFavoritosDefinidos_noFiltra() {
    assertThat(aplica(busquedaFavoritos(true, true), Set.of(), Set.of())).as("Sin favoritos definidos los interruptores no filtran")
        .containsExactly(3, 4, 1, 2);
  }

  @Test
  void getFiltro_favoritosDefinidosConInterruptoresApagados_noFiltra() {
    assertThat(aplica(busquedaFavoritos(false, false), Set.of("Neil Gaiman"), Set.of("Catalán")))
        .as("Con los interruptores apagados los favoritos no filtran")
        .containsExactly(3, 4, 1, 2);
  }

  @Test
  void getComparador_ordenPorPuntuacionDescendente_primeroLasMejorPuntuadasYSinPuntuarAlFinal() {
    List<LibroCalibre> libros = List.of(GOOD_OMENS.withDatosPropios(new DatosLibro(3, null)), MIRALL.withDatosPropios(new DatosLibro(5, "nota")),
        MIRALL_2.withDatosPropios(new DatosLibro(null, "solo notas")), SIN_DATOS);
    BusquedaLibroCalibre busqueda = busqueda(LIBRO_CALIBRE_ORDERING.POR_PUNTUACION, true, null, null);

    assertThat(libros.stream()
        .sorted(busqueda.getComparador())
        .map(LibroCalibre::getIdCalibre)
        .toList()).as("De más a menos estrellas; sin puntuación cuenta como 0 y desempata el título")
        .containsExactly(2, 1, 4, 3);
  }

  @Test
  void requiereDatosPropios_segunOrdenacion_soloAlOrdenarPorPuntuacion() {
    assertThat(busqueda(LIBRO_CALIBRE_ORDERING.POR_PUNTUACION, false, null, null).requiereDatosPropios()).as("Ordenar por puntuación")
        .isTrue();
    assertThat(busqueda(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null).requiereDatosPropios()).as("Ordenar por título")
        .isFalse();
  }

  private static BusquedaLibroCalibre busquedaSoloPuntuados(boolean soloPuntuados) {
    return new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, false, false, false, false,
        soloPuntuados);
  }

  @Test
  void getFiltroDatosPropios_soloPuntuados_excluyeLosQueNoTienenPuntuacionPropia() {
    List<LibroCalibre> libros = List.of(GOOD_OMENS.withDatosPropios(new DatosLibro(3, null)), MIRALL.withDatosPropios(new DatosLibro(null, "nota")),
        SIN_DATOS);

    assertThat(libros.stream()
        .filter(busquedaSoloPuntuados(true).getFiltroDatosPropios())
        .map(LibroCalibre::getIdCalibre)
        .toList()).as("Solo quedan los libros con puntuación propia; tener solo notas no basta")
        .containsExactly(1);
    assertThat(libros.stream()
        .filter(busquedaSoloPuntuados(false).getFiltroDatosPropios())
        .count()).as("Sin la casilla no se filtra nada")
        .isEqualTo(3);
  }

  @Test
  void requiereDatosPropios_soloPuntuados_necesitaDatosPropios() {
    assertThat(busquedaSoloPuntuados(true).requiereDatosPropios()).as("Para filtrar por puntuación hacen falta los datos propios")
        .isTrue();
  }

  private static final LibroCalibre CON_GENEROS = new LibroCalibre(7, "Con géneros", "Alguien", "Español", List.of())
      .withGeneros("Ciencia ficción, Fantasía");

  private static BusquedaLibroCalibre busquedaGeneros(String filtroGenero,
      boolean soloGenerosFavoritos) {
    return new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, filtroGenero, false, false, false,
        soloGenerosFavoritos, false);
  }

  @Test
  void getFiltro_filtroGenero_devuelveLosLibrosConEseGeneroSinTenerEnCuentaAcentos() {
    List<LibroCalibre> libros = List.of(CON_GENEROS, SIN_DATOS);

    assertThat(libros.stream()
        .filter(busquedaGeneros("FICCION", false).getFiltro(Set.of(), Set.of(), Set.of()))
        .map(LibroCalibre::getIdCalibre)
        .toList()).as("El filtro de género busca en todos los géneros del libro")
        .containsExactly(7);
    assertThat(libros.stream()
        .filter(busquedaGeneros("ficcion,fan", false).getFiltro(Set.of(), Set.of(), Set.of()))
        .count()).as("El filtro no debe coincidir a caballo entre dos géneros")
        .isZero();
  }

  @Test
  void getFiltro_soloGenerosFavoritos_devuelveLosLibrosConAlgunGeneroFavorito() {
    List<LibroCalibre> libros = List.of(CON_GENEROS, SIN_DATOS);

    assertThat(libros.stream()
        .filter(busquedaGeneros(null, true).getFiltro(Set.of(), Set.of(), Set.of("Fantasia")))
        .map(LibroCalibre::getIdCalibre)
        .toList()).as("Basta con que uno de los géneros sea favorito")
        .containsExactly(7);
    assertThat(libros.stream()
        .filter(busquedaGeneros(null, true).getFiltro(Set.of(), Set.of(), Set.of()))
        .count()).as("Sin géneros favoritos no se filtra")
        .isEqualTo(2);
  }
}
