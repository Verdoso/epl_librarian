package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.e2e.paginas.ColumnaLibros;
import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.Seccion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests e2e del menú lateral y del cambio de sección.
 */
class NavegacionE2EIT extends BaseE2E {

  private static final Pattern OPCION_ACTIVA = Pattern.compile("\\bactive\\b");

  static Stream<Arguments> textoPorSeccion() {
    return Stream.of(Arguments.of(Seccion.BIBLIOTECA, "Fecha corte de las novedades"), Arguments.of(Seccion.AUTORES, "Solo autores favoritos"),
        Arguments.of(Seccion.GENEROS, "Solo géneros favoritos"), Arguments.of(Seccion.IDIOMAS, "Solo idiomas favoritos"),
        Arguments.of(Seccion.GRAFICOS, "Autores"));
  }

  @Test
  void menu_cargaInicial_soloBibliotecaActiva() {
    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.opcionesMenuActivas()).hasCount(1);
    assertThat(principal.opcionMenu(Seccion.BIBLIOTECA)).hasClass(OPCION_ACTIVA);
  }

  @ParameterizedTest
  @MethodSource("textoPorSeccion")
  void menu_clicOpcion_muestraSeccionYMarcaOpcionActiva(Seccion seccion,
      String textoSeccion) {
    PaginaPrincipal principal = abreAplicacion();
    if (seccion == Seccion.BIBLIOTECA) {
      principal.irA(Seccion.AUTORES);
    }

    principal.irA(seccion);

    assertThat(principal.opcionesMenuActivas()).hasCount(1);
    assertThat(principal.opcionMenu(seccion)).hasClass(OPCION_ACTIVA);
    assertThat(principal.opcionMenu(seccion)).hasAttribute("aria-expanded", "true");
    assertThat(pagina().locator("#page-wrapper")).containsText(textoSeccion);
  }

  @Test
  void menu_volverABiblioteca_conservaFiltrosYResultados() {
    PaginaPrincipal principal = abreAplicacion();
    principal.biblioteca()
        .filtra(ColumnaLibros.TITULO, "dune");
    assertThat(principal.biblioteca()
        .titulos()).hasText(new String[] { "Dune", "El mesías de Dune" });

    principal.irA(Seccion.AUTORES);
    principal.irA(Seccion.BIBLIOTECA);

    assertThat(principal.biblioteca()
        .filtro(ColumnaLibros.TITULO)).hasValue("dune");
    assertThat(principal.biblioteca()
        .titulos()).hasText(new String[] { "Dune", "El mesías de Dune" });
  }
}
