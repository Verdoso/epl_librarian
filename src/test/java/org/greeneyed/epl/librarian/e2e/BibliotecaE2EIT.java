package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.assertj.core.api.Assertions;
import org.greeneyed.epl.librarian.e2e.pagines.ColumnaLlibres;
import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.pagines.SeccioBiblioteca;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.AriaRole;

/**
 * Tests e2e de la secció de biblioteca: llistat, paginació, ordenació, filtres,
 * interruptors, data base, detall i descarts.
 */
class BibliotecaE2EIT extends BaseE2E {

  /**
   * Primera pàgina per defecte: novetats posteriors a la data base ordenades per
   * títol.
   */
  private static final String[] NOVETATS_PRIMERA_PAGINA = { "Antología de relatos 1", "Antología de relatos 2", "Antología de relatos 3",
      "Antología de relatos 4", "Antología de relatos 5", "Antología de relatos 6", "Antología de relatos 7", "Antología de relatos 8",
      "Cien años de soledad", "Dune", "El mesías de Dune", "El nombre del viento", "El temor de un hombre sabio", "Fundación",
      "La plaça del Diamant" };

  private static final String[] DUNE = { "Dune", "El mesías de Dune" };

  private static final String PATRO_LLIBRES = "**/librarian/libros?**";

  private static final Map<String, Object> AMB_CALIBRE = Map.of("integracionCalibreHabilitada", true);

  static Stream<Arguments> filtres() {
    return Stream.of(Arguments.of(ColumnaLlibres.TITOL, "dune", DUNE),
        Arguments.of(ColumnaLlibres.COLLECCIO, "asesino", new String[] { "El nombre del viento", "El temor de un hombre sabio" }),
        Arguments.of(ColumnaLlibres.AUTOR, "rodoreda", new String[] { "La plaça del Diamant" }),
        Arguments.of(ColumnaLlibres.IDIOMA, "catal", new String[] { "La plaça del Diamant" }),
        Arguments.of(ColumnaLlibres.GENERES, "ciencia", new String[] { "Dune", "El mesías de Dune", "Fundación", "Yo, robot" }));
  }

  static Stream<Arguments> favorits() {
    return Stream.of(Arguments.of(ColumnaLlibres.AUTOR, (Consumer<EstatAplicacioE2E>) estat -> estat.marcaAutorsFavorits("Frank Herbert"), DUNE),
        Arguments.of(ColumnaLlibres.IDIOMA, (Consumer<EstatAplicacioE2E>) estat -> estat.marcaIdiomesFavorits("Catalán"),
            new String[] { "La plaça del Diamant" }),
        Arguments.of(ColumnaLlibres.GENERES, (Consumer<EstatAplicacioE2E>) estat -> estat.marcaGeneresFavorits("Fantasía"),
            new String[] { "El nombre del viento", "El temor de un hombre sabio" }));
  }

  static Stream<Arguments> interruptorsCapcalera() {
    return Stream.of(Arguments.of(ColumnaLlibres.AUTOR, "favoritos_autores=true"), Arguments.of(ColumnaLlibres.IDIOMA, "favoritos_idiomas=true"),
        Arguments.of(ColumnaLlibres.GENERES, "favoritos_generos=true"), Arguments.of(ColumnaLlibres.PUBLICACIO, "filtro_fecha=&"),
        Arguments.of(ColumnaLlibres.CALIBRE, "solo_no_en_propiedad=true"), Arguments.of(ColumnaLlibres.DESCART, "ocultar_descartados=true"));
  }

  static Stream<Arguments> ordenacions() {
    return Stream.of(Arguments.of(ColumnaLlibres.AUTOR, ColumnaLlibres.AUTOR, DadesProvaE2E.AUTOR_COLLECTIU),
        Arguments.of(ColumnaLlibres.COLLECCIO, ColumnaLlibres.COLLECCIO, ""), Arguments.of(ColumnaLlibres.IDIOMA, ColumnaLlibres.IDIOMA, "Catalán"),
        Arguments.of(ColumnaLlibres.PUBLICACIO, ColumnaLlibres.TITOL, "Dune"));
  }

  private SeccioBiblioteca obreBiblioteca() {
    return obreAplicacio().biblioteca();
  }

  @Test
  void llistat_carregaInicial_mostraPrimeraPaginaDeNovetatsOrdenadesPerTitol() {
    SeccioBiblioteca biblioteca = obreBiblioteca();

    assertThat(biblioteca.titols()).hasText(NOVETATS_PRIMERA_PAGINA);
    assertThat(biblioteca.taula()
        .enllacosPagina()).hasText(new String[] { "1", "2" });
    assertThat(biblioteca.dataBase()).hasValue("1/1/2020");
    assertThat(biblioteca.interruptor(ColumnaLlibres.PUBLICACIO)).isChecked();
    assertThat(biblioteca.selectorPerPagina()).hasValue("15");
  }

  @Test
  void llistat_filaDeLlibre_mostraTotesLesColumnes() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    Locator fila = biblioteca.taula()
        .fila("El nombre del viento");

    assertThat(fila.locator("td[data-label]")).hasText(
        new String[] { "El nombre del viento", "Crónica del asesino de reyes [1]", "Patrick Rothfuss", "Español", "Fantasía, Novela", "10-03-2021" },
        new LocatorAssertions.HasTextOptions().setUseInnerText(true));
  }

  @Test
  void llistat_senseIntegracioCalibre_amagaColumnesCalibreIDescartIMiniatures() {
    SeccioBiblioteca biblioteca = obreBiblioteca();

    assertThat(biblioteca.titols()).hasCount(15);
    assertThat(biblioteca.capcalera(ColumnaLlibres.CALIBRE)).hasCount(0);
    assertThat(biblioteca.capcalera(ColumnaLlibres.DESCART)).hasCount(0);
    assertThat(biblioteca.miniatures()).hasCount(0);
  }

  @Test
  void paginacio_seguentPagina_mostraLlibresRestants() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.taula()
        .seguentPagina();

    assertThat(biblioteca.titols()).hasText(new String[] { "Yo, robot" });
    assertThat(biblioteca.taula()
        .paginaActual()).hasText("2");
  }

  @Test
  void paginacio_menysLlibresPerPagina_demanaIMostraMenysFiles() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);
    List<Request> peticions = registraPeticions(PATRO_LLIBRES);

    biblioteca.mostraPerPagina(10);

    assertThat(biblioteca.titols()).hasCount(10);
    assertThat(biblioteca.taula()
        .enllacosPagina()).hasText(new String[] { "1", "2" });
    esperaPeticio(peticions, "por_pagina=10");
  }

  @Test
  void paginacio_mesLlibresPerPagina_demanaIMostraMesFiles() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.mostraPerPagina(25);

    assertThat(biblioteca.titols()).hasCount(16);
    assertThat(biblioteca.taula()
        .enllacosPagina()).hasText(new String[] { "1" });
  }

  @Test
  void paginacio_canviLlibresPerPaginaDesDeSegonaPagina_tornaAPrimeraPagina() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    biblioteca.taula()
        .seguentPagina();
    assertThat(biblioteca.titols()).hasText(new String[] { "Yo, robot" });

    biblioteca.mostraPerPagina(25);

    assertThat(biblioteca.taula()
        .paginaActual()).hasText("1");
    assertThat(biblioteca.titols()).hasCount(16);
  }

  @Test
  void novetats_desactivarInterruptor_mostraTotsElsLlibresSenseCanviarOrdre() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.commuta(ColumnaLlibres.PUBLICACIO);

    assertThat(biblioteca.interruptor(ColumnaLlibres.PUBLICACIO)).not()
        .isChecked();
    assertThat(biblioteca.titols()
        .last()).hasText("Good Omens");
    biblioteca.taula()
        .seguentPagina();
    assertThat(biblioteca.titols())
        .hasText(new String[] { "La plaça del Diamant", "Le Petit Prince", "Mirall trencat", "The Colour of Magic", "Yo, robot" });
  }

  @ParameterizedTest
  @MethodSource("interruptorsCapcalera")
  void interruptorCapcalera_commutar_filtraSenseCanviarOrdenacio(ColumnaLlibres columna,
      String parametreFiltre) {
    modificaSumari(AMB_CALIBRE);
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);
    List<Request> peticions = registraPeticions(PATRO_LLIBRES);

    biblioteca.commuta(columna);

    esperaPeticio(peticions, parametreFiltre);
    Assertions.assertThat(peticions)
        .as("Commutar l'interruptor de %s no ha de canviar l'ordenació per títol", columna.getEtiqueta())
        .allSatisfy(peticio -> Assertions.assertThat(peticio.url())
            .contains("orden=POR_TITULO"));
  }

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void ordenacio_clicTitol_inverteixOrdreAmbOSenseMiniatures(boolean miniatures) {
    modificaSumari(Map.of("miniaturasEnTabla", miniatures));
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()
        .first()).hasText("Antología de relatos 1");

    biblioteca.ordenaPer(ColumnaLlibres.TITOL);

    assertThat(biblioteca.titols()
        .first()).hasText("Yo, robot");

    biblioteca.ordenaPer(ColumnaLlibres.TITOL);

    assertThat(biblioteca.titols()
        .first()).hasText("Antología de relatos 1");
  }

  @ParameterizedTest
  @MethodSource("ordenacions")
  void ordenacio_clicColumna_ordenaAscendentPerAquellaColumna(ColumnaLlibres columnaOrdenacio,
      ColumnaLlibres columnaComprovada,
      String primerValor) {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.ordenaPer(columnaOrdenacio);

    assertThat(biblioteca.celles(columnaComprovada)
        .first()).hasText(primerValor);
  }

  @ParameterizedTest
  @MethodSource("filtres")
  void filtre_textAColumna_mostraNomesCoincidencies(ColumnaLlibres columna,
      String text,
      String[] titolsEsperats) {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.filtra(columna, text);

    assertThat(biblioteca.titols()).hasText(titolsEsperats);
  }

  @Test
  void filtre_esborrarAmbIcona_tornaAMostrarTotsElsLlibres() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    biblioteca.filtra(ColumnaLlibres.TITOL, "dune");
    assertThat(biblioteca.titols()).hasText(DUNE);

    biblioteca.esborraFiltre(ColumnaLlibres.TITOL);

    assertThat(biblioteca.filtre(ColumnaLlibres.TITOL)).hasValue("");
    assertThat(biblioteca.titols()).hasText(NOVETATS_PRIMERA_PAGINA);
  }

  @Test
  void filtre_variosFiltres_combinaCriteris() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    biblioteca.filtra(ColumnaLlibres.GENERES, "ciencia");
    assertThat(biblioteca.titols()).hasCount(4);

    biblioteca.filtra(ColumnaLlibres.AUTOR, "asimov");

    assertThat(biblioteca.titols()).hasText(new String[] { "Fundación", "Yo, robot" });
  }

  @ParameterizedTest
  @MethodSource("favorits")
  void favorits_activarInterruptor_filtraIPersisteixEnRecarregar(ColumnaLlibres columna,
      Consumer<EstatAplicacioE2E> marcaFavorits,
      String[] titolsEsperats) {
    marcaFavorits.accept(estat());
    PaginaPrincipal principal = obreAplicacio();
    SeccioBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.interruptor(columna)).not()
        .isChecked();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.commuta(columna);

    assertThat(biblioteca.titols()).hasText(titolsEsperats);
    principal.recarrega();
    assertThat(principal.biblioteca()
        .interruptor(columna)).isChecked();
    assertThat(principal.biblioteca()
        .titols()).hasText(titolsEsperats);
  }

  @Test
  void dataBase_clicHoy_desaPreferenciaIOcultaLlibresAnteriors() {
    PaginaPrincipal principal = obreAplicacio();
    SeccioBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.titols()).hasCount(15);
    LocalDate avui = LocalDate.now();

    biblioteca.fixaDataBaseAvui();

    assertThat(principal.notificacions())
        .containsText("Fecha base " + avui.format(DateTimeFormatter.ofPattern("d/M/yyyy")) + " almacenada en las preferencias");
    Assertions.assertThat(preferencies().getFechaBase())
        .as("La data base s'ha de desar a les preferències")
        .contains(avui);
    assertThat(biblioteca.titols()).hasCount(0);
  }

  @Test
  void detall_llibreAmbDosMagnets_mostraSinopsiDadesIEnllacos() {
    SeccioBiblioteca biblioteca = obreBiblioteca();

    biblioteca.obreDetall(DadesProvaE2E.TITOL_AMB_DOS_MAGNETS);

    Locator detall = biblioteca.detall();
    assertThat(detall).containsText(DadesProvaE2E.SINOPSI_AMB_DOS_MAGNETS);
    assertThat(detall).containsText("v.1 - 101 pàginas ( Patrick Rothfuss ) - Publicado en 1951");
    assertThat(enllac(detall, "En ePubLibre")).hasAttribute("href", "https://www.epublibre.org/libro/detalle/" + DadesProvaE2E.ID_AMB_DOS_MAGNETS);
    assertThat(enllac(detall, "Descarga 1")).hasAttribute("href",
        Pattern.compile("^magnet:\\?xt=urn:btih:0123456789ABCDEF0123456789ABCDEF01234567&dn=EPL_1_El%20nombre%20del%20viento&tr=.+"));
    assertThat(enllac(detall, "Descarga 2")).hasAttribute("href",
        Pattern.compile("^magnet:\\?xt=urn:btih:89ABCDEF0123456789ABCDEF0123456789ABCDEF&.+"));
  }

  @Test
  void detall_llibreAmbUnMagnet_mostraUnSolBotoDeDescarrega() {
    SeccioBiblioteca biblioteca = obreBiblioteca();

    biblioteca.obreDetall("Dune");

    assertThat(enllac(biblioteca.detall(), "Descarga")).hasText(Pattern.compile("^\\s*Descarga\\s*$"));
  }

  @Test
  void detall_segonClic_plegaElDetall() {
    SeccioBiblioteca biblioteca = obreBiblioteca();
    biblioteca.obreDetall("Dune");
    assertThat(biblioteca.detall()).isVisible();

    biblioteca.obreDetall("Dune");

    assertThat(biblioteca.detall()).hasCount(0);
  }

  @Test
  void calibre_integracioHabilitada_mostraColumnesCalibreIDescart() {
    modificaSumari(AMB_CALIBRE);

    SeccioBiblioteca biblioteca = obreBiblioteca();

    assertThat(biblioteca.capcalera(ColumnaLlibres.CALIBRE)).isVisible();
    assertThat(biblioteca.capcalera(ColumnaLlibres.DESCART)).isVisible();
    assertThat(biblioteca.celles(ColumnaLlibres.CALIBRE)).hasCount(15);
  }

  @Test
  void descart_clicBotoDescartar_desaPreferenciaIMostraMissatge() {
    modificaSumari(AMB_CALIBRE);
    PaginaPrincipal principal = obreAplicacio();
    SeccioBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.celles(ColumnaLlibres.DESCART)).hasCount(15);

    biblioteca.commutaDescart("Dune");

    assertThat(principal.notificacions()).containsText("Dune descartado");
    Assertions.assertThat(preferencies().getDescartadosOcultos())
        .as("El llibre descartat s'ha de desar a les preferències")
        .containsExactly(6);
  }

  @Test
  void descart_llibreDescartatIClicBoto_elTornaAMostrar() {
    estat().descarta(6);
    modificaSumari(AMB_CALIBRE);
    PaginaPrincipal principal = obreAplicacio();
    SeccioBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.celles(ColumnaLlibres.DESCART)).hasCount(15);

    biblioteca.commutaDescart("Dune");

    assertThat(principal.notificacions()).containsText("Dune mostrado");
    Assertions.assertThat(preferencies().getDescartadosOcultos())
        .as("El llibre ja no ha de constar com a descartat")
        .isEmpty();
  }

  @Test
  void descart_ocultarDescartats_amagaElsLlibresDescartats() {
    estat().descarta(6);
    modificaSumari(AMB_CALIBRE);
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.taula()
        .fila("Dune")).hasCount(1);

    biblioteca.commuta(ColumnaLlibres.DESCART);

    assertThat(biblioteca.taula()
        .fila("Dune")).hasCount(0);
    assertThat(biblioteca.titols()).hasCount(15);
  }

  @Test
  void calibre_nomesNoEnPropietat_demanaLlibresQueNoTinc() {
    modificaSumari(AMB_CALIBRE);
    List<Request> peticions = registraPeticions(PATRO_LLIBRES);
    SeccioBiblioteca biblioteca = obreBiblioteca();
    assertThat(biblioteca.titols()).hasCount(15);

    biblioteca.commuta(ColumnaLlibres.CALIBRE);

    assertThat(biblioteca.interruptor(ColumnaLlibres.CALIBRE)).isChecked();
    esperaPeticio(peticions, "solo_no_en_propiedad=true");
  }

  @Test
  void miniatures_activades_mostraPortadaACadaFila() {
    modificaSumari(Map.of("miniaturasEnTabla", true));

    SeccioBiblioteca biblioteca = obreBiblioteca();

    assertThat(biblioteca.miniatures()).hasCount(15);
    assertThat(biblioteca.miniatures()
        .first()).hasAttribute("src", "https://i.imgur.com/portada13.jpg");
  }

  private void esperaPeticio(List<Request> peticions,
      String parametre) {
    pagina().waitForCondition(() -> peticions.stream()
        .anyMatch(peticio -> peticio.url()
            .contains(parametre)),
        new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  /**
   * El nom accessible dels botons inclou el glif de la icona: es cerca per
   * subcadena.
   */
  private static Locator enllac(Locator contenidor,
      String nom) {
    return contenidor.getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(nom));
  }
}
