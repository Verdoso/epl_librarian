package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.e2e.pagines.ColumnaLlibres;
import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.pagines.Seccio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests e2e del menú lateral i del canvi de secció.
 */
class NavegacioE2EIT extends BaseE2E {

  private static final Pattern OPCIO_ACTIVA = Pattern.compile("\\bactive\\b");

  static Stream<Arguments> textPerSeccio() {
    return Stream.of(Arguments.of(Seccio.BIBLIOTECA, "Fecha corte de las novedades"), Arguments.of(Seccio.AUTORS, "Solo autores favoritos"),
        Arguments.of(Seccio.GENERES, "Solo géneros favoritos"), Arguments.of(Seccio.IDIOMES, "Solo idiomas favoritos"),
        Arguments.of(Seccio.GRAFICS, "Autores"));
  }

  @Test
  void menu_carregaInicial_nomesBibliotecaActiva() {
    PaginaPrincipal principal = obreAplicacio();

    assertThat(principal.opcionsMenuActives()).hasCount(1);
    assertThat(principal.opcioMenu(Seccio.BIBLIOTECA)).hasClass(OPCIO_ACTIVA);
  }

  @ParameterizedTest
  @MethodSource("textPerSeccio")
  void menu_clicOpcio_mostraSeccioIMarcaOpcioActiva(Seccio seccio,
      String textSeccio) {
    PaginaPrincipal principal = obreAplicacio();
    if (seccio == Seccio.BIBLIOTECA) {
      principal.vesA(Seccio.AUTORS);
    }

    principal.vesA(seccio);

    assertThat(principal.opcionsMenuActives()).hasCount(1);
    assertThat(principal.opcioMenu(seccio)).hasClass(OPCIO_ACTIVA);
    assertThat(principal.opcioMenu(seccio)).hasAttribute("aria-expanded", "true");
    assertThat(pagina().locator("#page-wrapper")).containsText(textSeccio);
  }

  @Test
  void menu_tornarABiblioteca_conservaFiltresIResultats() {
    PaginaPrincipal principal = obreAplicacio();
    principal.biblioteca()
        .filtra(ColumnaLlibres.TITOL, "dune");
    assertThat(principal.biblioteca()
        .titols()).hasText(new String[] { "Dune", "El mesías de Dune" });

    principal.vesA(Seccio.AUTORS);
    principal.vesA(Seccio.BIBLIOTECA);

    assertThat(principal.biblioteca()
        .filtre(ColumnaLlibres.TITOL)).hasValue("dune");
    assertThat(principal.biblioteca()
        .titols()).hasText(new String[] { "Dune", "El mesías de Dune" });
  }
}
