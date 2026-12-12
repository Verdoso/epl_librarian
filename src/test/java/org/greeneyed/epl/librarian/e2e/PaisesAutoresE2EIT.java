package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import org.assertj.core.api.Assertions;
import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.Seccion;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionAutores;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests e2e de la columna de país de la sección de autores. La búsqueda en
 * Wikidata está deshabilitada en los tests: los países se asignan como si se
 * hubieran encontrado.
 */
class PaisesAutoresE2EIT extends BaseE2E {

  private static final String RODOREDA = "Mercè Rodoreda";
  private static final String ASIMOV = "Isaac Asimov";
  private static final String HERBERT = "Frank Herbert";
  private static final String PRATCHETT = "Terry Pratchett";

  @BeforeEach
  void asignaPaises() {
    estado().asignaPaisesAutores(DatosPruebaE2E.PAISES_AUTORES);
  }

  private SeccionAutores abreAutores() {
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.AUTORES);
    SeccionAutores autores = principal.autores();
    assertThat(autores.nombres()).hasCount(DatosPruebaE2E.TOTAL_AUTORES);
    return autores;
  }

  @Test
  void listado_autoresConPais_muestraPaisYCuantosAutoresLoTienen() {
    SeccionAutores autores = abreAutores();

    assertThat(autores.paisDe(RODOREDA)).hasText("España");
    assertThat(autores.paisDe(ASIMOV)).hasText("Estados Unidos, Rusia");
    assertThat(autores.paisDe(PRATCHETT)).hasText("");
    assertThat(autores.resumenPaises())
        .containsText("País conocido de " + DatosPruebaE2E.TOTAL_AUTORES_CON_PAIS + " de " + DatosPruebaE2E.TOTAL_AUTORES + " autores");
  }

  @Test
  void filtro_textoDePais_muestraSoloLosAutoresDeEsePais() {
    SeccionAutores autores = abreAutores();

    autores.filtraPorPais("estados");

    assertThat(autores.nombres()).hasText(new String[] { HERBERT, ASIMOV });
  }

  @Test
  void filtro_borrarConIcono_vuelveAMostrarTodosLosAutores() {
    SeccionAutores autores = abreAutores();
    autores.filtraPorPais("colombia");
    assertThat(autores.nombres()).hasCount(1);

    autores.borraFiltroPais();

    assertThat(autores.filtroPais()).hasValue("");
    assertThat(autores.nombres()).hasCount(DatosPruebaE2E.TOTAL_AUTORES);
  }

  @Test
  void ordenacion_dosClicsEnPais_muestraPrimeroElUltimoPaisAlfabetico() {
    SeccionAutores autores = abreAutores();

    autores.tabla()
        .ordenaPor(SeccionAutores.COLUMNA_PAIS);
    autores.tabla()
        .ordenaPor(SeccionAutores.COLUMNA_PAIS);

    assertThat(autores.nombres()
        .first()).hasText(ASIMOV);
  }

  @Test
  void edicion_fijarPaisAMano_loMuestraYLoGuardaComoManual() {
    SeccionAutores autores = abreAutores();

    pagina().waitForResponse(respuesta -> respuesta.url()
        .endsWith("/librarian/autores/pais") && respuesta.ok(), () -> autores.fijaPais(PRATCHETT, "  Reino Unido "));

    assertThat(autores.paisDe(PRATCHETT)).hasText("Reino Unido");
    Assertions.assertThat(paisesAutores().leeTodos()
        .get(PRATCHETT))
        .as("El país se guarda limpio y como manual")
        .extracting(PaisAutor::pais, PaisAutor::estado)
        .containsExactly("Reino Unido", EstadoPaisAutor.MANUAL);
  }
}
