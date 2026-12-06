package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.assertj.core.api.Assertions;
import org.greeneyed.epl.librarian.e2e.pagines.ColumnaLlibres;
import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.pagines.Seccio;
import org.greeneyed.epl.librarian.e2e.pagines.SeccioElements;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Tests e2e de les llistes d'autors, gèneres i idiomes, que comparteixen
 * comportament: llistat amb el nombre de llibres, ordenació, filtre, favorits i
 * accés als llibres de cada element.
 */
class LlistesElementsE2EIT extends BaseE2E {

  /**
   * Dades esperades de cada llista amb la biblioteca de prova.
   */
  @Getter
  @RequiredArgsConstructor
  enum Llista {

    AUTORS(Seccio.AUTORS, "Solo autores favoritos", "/librarian/preferences/autoresFavoritos", DadesProvaE2E.TOTAL_AUTORS,
        DadesProvaE2E.AUTOR_COLLECTIU, "Frank Herbert", "2", DadesProvaE2E.AUTOR_COLLECTIU, "rod", "Mercè Rodoreda", ColumnaLlibres.AUTOR,
        new String[] { "Dune", "El mesías de Dune" }, PreferencesService::getAutoresPreferidos, EstatAplicacioE2E::marcaAutorsFavorits),

    GENERES(Seccio.GENERES, "Solo géneros favoritos", "/librarian/preferences/generosFavoritos", DadesProvaE2E.TOTAL_GENERES, "Ciencia ficción",
        "Ciencia ficción", "4", "Relatos", "infan", "Infantil", ColumnaLlibres.GENERES,
        new String[] { "Dune", "El mesías de Dune", "Fundación", "Yo, robot" }, PreferencesService::getGenerosPreferidos,
        EstatAplicacioE2E::marcaGeneresFavorits),

    IDIOMES(Seccio.IDIOMES, "Solo idiomas favoritos", "/librarian/preferences/idiomasFavoritos", DadesProvaE2E.TOTAL_IDIOMES, "Catalán", "Catalán",
        "2", "Español", "fran", "Francés", ColumnaLlibres.IDIOMA, new String[] { "La plaça del Diamant" }, PreferencesService::getIdiomasPreferidos,
        EstatAplicacioE2E::marcaIdiomesFavorits);

    private final Seccio seccio;
    private final String interruptorFavorits;
    private final String rutaFavorits;
    private final int total;
    private final String primerPerNom;
    private final String element;
    private final String llibresElement;
    private final String ambMesLlibres;
    private final String textFiltre;
    private final String resultatFiltre;
    private final ColumnaLlibres columnaBiblioteca;
    private final String[] novetatsElement;
    private final Function<PreferencesService, Set<String>> favoritsDesats;
    private final BiConsumer<EstatAplicacioE2E, String[]> marcaFavorits;
  }

  private SeccioElements obreLlista(PaginaPrincipal principal,
      Llista llista) {
    principal.vesA(llista.getSeccio());
    return principal.elements();
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void llistat_carregaInicial_mostraElementsOrdenatsPerNomAmbNombreDeLlibres(Llista llista) {
    SeccioElements elements = obreLlista(obreAplicacio(), llista);

    assertThat(elements.noms()).hasCount(llista.getTotal());
    assertThat(elements.noms()
        .first()).hasText(llista.getPrimerPerNom());
    assertThat(elements.llibresDe(llista.getElement())).hasText(llista.getLlibresElement());
    assertThat(elements.interruptorFavorits(llista.getInterruptorFavorits())).not()
        .isChecked();
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void ordenacio_dosClicsANombreDeLlibres_mostraPrimerElQueEnTeMes(Llista llista) {
    SeccioElements elements = obreLlista(obreAplicacio(), llista);
    assertThat(elements.noms()).hasCount(llista.getTotal());

    elements.taula()
        .ordenaPer(SeccioElements.COLUMNA_LLIBRES);
    elements.taula()
        .ordenaPer(SeccioElements.COLUMNA_LLIBRES);

    assertThat(elements.noms()
        .first()).hasText(llista.getAmbMesLlibres());
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void filtre_textParcial_mostraNomesCoincidencies(Llista llista) {
    SeccioElements elements = obreLlista(obreAplicacio(), llista);
    assertThat(elements.noms()).hasCount(llista.getTotal());

    elements.filtra(llista.getTextFiltre());

    assertThat(elements.noms()).hasText(new String[] { llista.getResultatFiltre() });
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void favorit_marcarCasella_desaPreferencia(Llista llista) {
    SeccioElements elements = obreLlista(obreAplicacio(), llista);
    assertThat(elements.noms()).hasCount(llista.getTotal());

    pagina().waitForResponse(resposta -> resposta.url()
        .endsWith(llista.getRutaFavorits()) && resposta.ok(), () -> elements.commutaFavorit(llista.getElement()));

    assertThat(elements.casellaFavorit(llista.getElement())).isChecked();
    Assertions.assertThat(llista.getFavoritsDesats()
        .apply(preferencies()))
        .as("L'element marcat s'ha de desar com a favorit")
        .containsExactly(llista.getElement());
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void favorit_desmarcarCasella_elTreuDeFavorits(Llista llista) {
    llista.getMarcaFavorits()
        .accept(estat(), new String[] { llista.getElement() });
    SeccioElements elements = obreLlista(obreAplicacio(), llista);
    assertThat(elements.casellaFavorit(llista.getElement())).isChecked();

    pagina().waitForResponse(resposta -> resposta.url()
        .endsWith(llista.getRutaFavorits()) && resposta.ok(), () -> elements.commutaFavorit(llista.getElement()));

    assertThat(elements.casellaFavorit(llista.getElement())).not()
        .isChecked();
    Assertions.assertThat(llista.getFavoritsDesats()
        .apply(preferencies()))
        .as("L'element desmarcat ja no ha de ser favorit")
        .isEmpty();
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void favorits_activarInterruptor_mostraNomesFavorits(Llista llista) {
    llista.getMarcaFavorits()
        .accept(estat(), new String[] { llista.getElement() });
    SeccioElements elements = obreLlista(obreAplicacio(), llista);
    assertThat(elements.noms()).hasCount(llista.getTotal());

    elements.commutaFavorits(llista.getInterruptorFavorits());

    assertThat(elements.noms()).hasText(new String[] { llista.getElement() });
  }

  @ParameterizedTest
  @EnumSource(Llista.class)
  void dobleClic_element_obreBibliotecaFiltradaPerAquellElement(Llista llista) {
    PaginaPrincipal principal = obreAplicacio();
    SeccioElements elements = obreLlista(principal, llista);
    assertThat(elements.noms()).hasCount(llista.getTotal());

    elements.obreLlibresDe(llista.getElement());

    assertThat(principal.opcioMenu(Seccio.BIBLIOTECA)).hasAttribute("aria-expanded", "true");
    assertThat(principal.biblioteca()
        .filtre(llista.getColumnaBiblioteca())).hasValue(llista.getElement());
    assertThat(principal.biblioteca()
        .titols()).hasText(llista.getNovetatsElement());
  }
}
