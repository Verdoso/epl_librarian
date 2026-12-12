package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.Seccion;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionGraficos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;

/**
 * Tests e2e de la sección de gráficos.
 */
class GraficosE2EIT extends BaseE2E {

  private static final Page.WaitForConditionOptions ESPERA = new Page.WaitForConditionOptions().setTimeout(5_000);

  static Stream<Arguments> pestanas() {
    return Stream.of(Arguments.of("Autores", "autores-chart", "**/librarian/autores?**", "por_pagina=30"),
        Arguments.of("Generos", "generos-chart", "**/librarian/generos?**", "por_pagina=30"),
        Arguments.of("Idiomas", "idiomas-chart", "**/librarian/idiomas?**", "por_pagina=20"),
        Arguments.of("Países", "paises-chart", "**/librarian/paises?**", "por_pagina=20"),
        Arguments.of("Continentes", "continentes-chart", "**/librarian/continentes?**", "por_pagina=20"));
  }

  private SeccionGraficos abreGraficos() {
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.GRAFICOS);
    return principal.graficos();
  }

  @Test
  void graficos_abrir_muestraPestanaAutoresConGraficoDibujado() {
    SeccionGraficos graficos = abreGraficos();

    assertThat(graficos.pestana("Autores")).hasAttribute("aria-selected", "true");
    assertThat(graficos.grafico("autores-chart")).isVisible();
    pagina().waitForCondition(() -> graficos.estaDibujado("autores-chart"), ESPERA);
  }

  @ParameterizedTest
  @MethodSource("pestanas")
  void graficos_abrirPestana_dibujaElGraficoConLosElementosConMasLibros(String pestana,
      String idGrafico,
      String patronPeticion,
      String tamanoPeticion) {
    // Los gráficos de países y continentes necesitan autores con país
    estado().asignaPaisesAutores(DatosPruebaE2E.PAISES_AUTORES);
    List<Request> peticiones = registraPeticiones(patronPeticion);
    SeccionGraficos graficos = abreGraficos();

    graficos.abrePestana(pestana);

    assertThat(graficos.pestana(pestana)).hasAttribute("aria-selected", "true");
    assertThat(graficos.grafico(idGrafico)).isVisible();
    pagina().waitForCondition(() -> graficos.estaDibujado(idGrafico), ESPERA);
    pagina().waitForCondition(() -> peticiones.stream()
        .anyMatch(peticion -> peticion.url()
            .contains("orden=POR_LIBROS")
            && peticion.url()
                .contains("desc=true")
            && peticion.url()
                .contains(tamanoPeticion)),
        ESPERA);
  }

  @Test
  void graficos_sinIntegracionCalibre_noMuestraInterruptorCalibre() {
    SeccionGraficos graficos = abreGraficos();
    assertThat(graficos.grafico("autores-chart")).isVisible();

    assertThat(graficos.interruptorCalibre()).hasCount(0);
  }

  @Test
  void graficos_activarCalibre_pideLosAutoresDeLaBibliotecaPropia() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<Request> peticiones = registraPeticiones("**/librarian/top_autores_propios?**");
    SeccionGraficos graficos = abreGraficos();

    graficos.interruptorCalibre()
        .click();

    pagina().waitForCondition(() -> !peticiones.isEmpty(), ESPERA);
  }
}
