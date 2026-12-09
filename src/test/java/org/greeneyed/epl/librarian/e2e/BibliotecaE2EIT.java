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
import org.greeneyed.epl.librarian.e2e.paginas.ColumnaLibros;
import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionBiblioteca;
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
 * Tests e2e de la sección de biblioteca: listado, paginación, ordenación,
 * filtros, interruptores, fecha base, detalle y descartes.
 */
class BibliotecaE2EIT extends BaseE2E {

  /**
   * Primera página por defecto: novedades posteriores a la fecha base ordenadas
   * por título.
   */
  private static final String[] NOVEDADES_PRIMERA_PAGINA = { "Antología de relatos 1", "Antología de relatos 2", "Antología de relatos 3",
      "Antología de relatos 4", "Antología de relatos 5", "Antología de relatos 6", "Antología de relatos 7", "Antología de relatos 8",
      "Cien años de soledad", "Dune", "El mesías de Dune", "El nombre del viento", "El temor de un hombre sabio", "Fundación",
      "La plaça del Diamant" };

  private static final String[] DUNE = { "Dune", "El mesías de Dune" };

  private static final String PATRON_LIBROS = "**/librarian/libros?**";

  private static final Map<String, Object> CON_CALIBRE = Map.of("integracionCalibreHabilitada", true);

  static Stream<Arguments> filtros() {
    return Stream.of(Arguments.of(ColumnaLibros.TITULO, "dune", DUNE),
        Arguments.of(ColumnaLibros.COLECCION, "asesino", new String[] { "El nombre del viento", "El temor de un hombre sabio" }),
        Arguments.of(ColumnaLibros.AUTOR, "rodoreda", new String[] { "La plaça del Diamant" }),
        Arguments.of(ColumnaLibros.IDIOMA, "catal", new String[] { "La plaça del Diamant" }),
        Arguments.of(ColumnaLibros.GENEROS, "ciencia", new String[] { "Dune", "El mesías de Dune", "Fundación", "Yo, robot" }));
  }

  static Stream<Arguments> favoritos() {
    return Stream.of(Arguments.of(ColumnaLibros.AUTOR, (Consumer<EstadoAplicacionE2E>) estado -> estado.marcaAutoresFavoritos("Frank Herbert"), DUNE),
        Arguments.of(ColumnaLibros.IDIOMA, (Consumer<EstadoAplicacionE2E>) estado -> estado.marcaIdiomasFavoritos("Catalán"),
            new String[] { "La plaça del Diamant" }),
        Arguments.of(ColumnaLibros.GENEROS, (Consumer<EstadoAplicacionE2E>) estado -> estado.marcaGenerosFavoritos("Fantasía"),
            new String[] { "El nombre del viento", "El temor de un hombre sabio" }));
  }

  static Stream<Arguments> botonesFiltroConFavoritos() {
    return Stream.of(
        Arguments.of(ColumnaLibros.AUTOR, (Consumer<EstadoAplicacionE2E>) estado -> estado.marcaAutoresFavoritos("Frank Herbert"),
            (Consumer<SeccionBiblioteca>) biblioteca -> biblioteca.filtraPorAutor("Dune", "Frank Herbert"), "Frank Herbert",
            "favoritos_autores=false", DUNE),
        Arguments.of(ColumnaLibros.IDIOMA, (Consumer<EstadoAplicacionE2E>) estado -> estado.marcaIdiomasFavoritos("Catalán"),
            (Consumer<SeccionBiblioteca>) biblioteca -> biblioteca.filtraPorIdiomaDe("La plaça del Diamant"), "Catalán", "favoritos_idiomas=false",
            new String[] { "La plaça del Diamant" }));
  }

  static Stream<Arguments> interruptoresCabecera() {
    return Stream.of(Arguments.of(ColumnaLibros.AUTOR, "favoritos_autores=true"), Arguments.of(ColumnaLibros.IDIOMA, "favoritos_idiomas=true"),
        Arguments.of(ColumnaLibros.GENEROS, "favoritos_generos=true"), Arguments.of(ColumnaLibros.PUBLICACION, "filtro_fecha=&"),
        Arguments.of(ColumnaLibros.CALIBRE, "solo_no_en_propiedad=true"), Arguments.of(ColumnaLibros.DESCARTE, "ocultar_descartados=true"));
  }

  static Stream<Arguments> ordenaciones() {
    return Stream.of(Arguments.of(ColumnaLibros.AUTOR, ColumnaLibros.AUTOR, DatosPruebaE2E.AUTOR_COLECTIVO),
        Arguments.of(ColumnaLibros.COLECCION, ColumnaLibros.COLECCION, ""), Arguments.of(ColumnaLibros.IDIOMA, ColumnaLibros.IDIOMA, "Catalán"),
        Arguments.of(ColumnaLibros.PUBLICACION, ColumnaLibros.TITULO, "Dune"));
  }

  private SeccionBiblioteca abreBiblioteca() {
    return abreAplicacion().biblioteca();
  }

  @Test
  void listado_cargaInicial_muestraPrimeraPaginaDeNovedadesOrdenadasPorTitulo() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    assertThat(biblioteca.titulos()).hasText(NOVEDADES_PRIMERA_PAGINA);
    assertThat(biblioteca.tabla()
        .enlacesPagina()).hasText(new String[] { "1", "2" });
    assertThat(biblioteca.fechaBase()).hasValue("1/1/2020");
    assertThat(biblioteca.interruptor(ColumnaLibros.PUBLICACION)).isChecked();
    assertThat(biblioteca.selectorPorPagina()).hasValue("15");
  }

  @Test
  void listado_filaDeLibro_muestraTodasLasColumnas() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    Locator fila = biblioteca.tabla()
        .fila("El nombre del viento");

    assertThat(fila.locator("td[data-label]")).hasText(
        new String[] { "El nombre del viento", "Crónica del asesino de reyes [1]", "Patrick Rothfuss", "Español", "Fantasía, Novela", "10-03-2021" },
        new LocatorAssertions.HasTextOptions().setUseInnerText(true));
  }

  @Test
  void listado_sinIntegracionCalibre_ocultaColumnasCalibreYDescarteYMiniaturas() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    assertThat(biblioteca.titulos()).hasCount(15);
    assertThat(biblioteca.cabecera(ColumnaLibros.CALIBRE)).hasCount(0);
    assertThat(biblioteca.cabecera(ColumnaLibros.DESCARTE)).hasCount(0);
    assertThat(biblioteca.miniaturas()).hasCount(0);
  }

  @Test
  void paginacion_paginaSiguiente_muestraLibrosRestantes() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.tabla()
        .paginaSiguiente();

    assertThat(biblioteca.titulos()).hasText(new String[] { "Yo, robot" });
    assertThat(biblioteca.tabla()
        .paginaActual()).hasText("2");
  }

  @Test
  void paginacion_menosLibrosPorPagina_pideYMuestraMenosFilas() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);
    List<Request> peticiones = registraPeticiones(PATRON_LIBROS);

    biblioteca.muestraPorPagina(10);

    assertThat(biblioteca.titulos()).hasCount(10);
    assertThat(biblioteca.tabla()
        .enlacesPagina()).hasText(new String[] { "1", "2" });
    esperaPeticion(peticiones, "por_pagina=10");
  }

  @Test
  void paginacion_masLibrosPorPagina_pideYMuestraMasFilas() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.muestraPorPagina(25);

    assertThat(biblioteca.titulos()).hasCount(16);
    assertThat(biblioteca.tabla()
        .enlacesPagina()).hasText(new String[] { "1" });
  }

  @Test
  void paginacion_cambioLibrosPorPaginaDesdeSegundaPagina_vuelveAPrimeraPagina() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.tabla()
        .paginaSiguiente();
    assertThat(biblioteca.titulos()).hasText(new String[] { "Yo, robot" });

    biblioteca.muestraPorPagina(25);

    assertThat(biblioteca.tabla()
        .paginaActual()).hasText("1");
    assertThat(biblioteca.titulos()).hasCount(16);
  }

  @Test
  void novedades_desactivarInterruptor_muestraTodosLosLibrosSinCambiarOrden() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.conmuta(ColumnaLibros.PUBLICACION);

    assertThat(biblioteca.interruptor(ColumnaLibros.PUBLICACION)).not()
        .isChecked();
    assertThat(biblioteca.titulos()
        .last()).hasText("Good Omens");
    biblioteca.tabla()
        .paginaSiguiente();
    assertThat(biblioteca.titulos())
        .hasText(new String[] { "La plaça del Diamant", "Le Petit Prince", "Mirall trencat", "The Colour of Magic", "Yo, robot" });
  }

  @ParameterizedTest
  @MethodSource("interruptoresCabecera")
  void interruptorCabecera_conmutar_filtraSinCambiarOrdenacion(ColumnaLibros columna,
      String parametroFiltro) {
    modificaSumario(CON_CALIBRE);
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);
    List<Request> peticiones = registraPeticiones(PATRON_LIBROS);

    biblioteca.conmuta(columna);

    esperaPeticion(peticiones, parametroFiltro);
    Assertions.assertThat(peticiones)
        .as("Conmutar el interruptor de %s no debe cambiar la ordenación por título", columna.getEtiqueta())
        .allSatisfy(peticion -> Assertions.assertThat(peticion.url())
            .contains("orden=POR_TITULO"));
  }

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void ordenacion_clicTitulo_invierteOrdenConOSinMiniaturas(boolean miniaturas) {
    modificaSumario(Map.of("miniaturasEnTabla", miniaturas));
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()
        .first()).hasText("Antología de relatos 1");

    biblioteca.ordenaPor(ColumnaLibros.TITULO);

    assertThat(biblioteca.titulos()
        .first()).hasText("Yo, robot");

    biblioteca.ordenaPor(ColumnaLibros.TITULO);

    assertThat(biblioteca.titulos()
        .first()).hasText("Antología de relatos 1");
  }

  @ParameterizedTest
  @MethodSource("ordenaciones")
  void ordenacion_clicColumna_ordenaAscendentePorEsaColumna(ColumnaLibros columnaOrdenacion,
      ColumnaLibros columnaComprobada,
      String primerValor) {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.ordenaPor(columnaOrdenacion);

    assertThat(biblioteca.celdas(columnaComprobada)
        .first()).hasText(primerValor);
  }

  @ParameterizedTest
  @MethodSource("filtros")
  void filtro_textoEnColumna_muestraSoloCoincidencias(ColumnaLibros columna,
      String texto,
      String[] titulosEsperados) {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.filtra(columna, texto);

    assertThat(biblioteca.titulos()).hasText(titulosEsperados);
  }

  @Test
  void filtro_borrarConIcono_vuelveAMostrarTodosLosLibros() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.filtra(ColumnaLibros.TITULO, "dune");
    assertThat(biblioteca.titulos()).hasText(DUNE);

    biblioteca.borraFiltro(ColumnaLibros.TITULO);

    assertThat(biblioteca.filtro(ColumnaLibros.TITULO)).hasValue("");
    assertThat(biblioteca.titulos()).hasText(NOVEDADES_PRIMERA_PAGINA);
  }

  @Test
  void filtro_clicBotonColeccion_escribeColeccionEnFiltroYMuestraSoloSusLibros() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    biblioteca.filtraPorColeccionDe("El mesías de Dune");

    assertThat(biblioteca.filtro(ColumnaLibros.COLECCION)).hasValue("Dune");
    assertThat(biblioteca.titulos()).hasText(DUNE);
  }

  @Test
  void filtro_libroSinColeccion_noMuestraBotonColeccion() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    assertThat(biblioteca.botonFiltroColeccion("Cien años de soledad")).hasCount(0);
    assertThat(biblioteca.botonFiltroColeccion("Dune")).isVisible();
  }

  @Test
  void filtro_clicBotonAutor_escribeAutorEnFiltroYMuestraSoloSusLibros() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    biblioteca.filtraPorAutor("El mesías de Dune", "Frank Herbert");

    assertThat(biblioteca.filtro(ColumnaLibros.AUTOR)).hasValue("Frank Herbert");
    assertThat(biblioteca.titulos()).hasText(DUNE);
  }

  @Test
  void filtro_libroConVariosAutores_muestraUnBotonPorAutorYFiltraPorElElegido() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.conmuta(ColumnaLibros.PUBLICACION);
    biblioteca.filtra(ColumnaLibros.TITULO, "good omens");
    assertThat(biblioteca.botonesFiltroAutor("Good Omens")).hasCount(2);
    assertThat(biblioteca.celdas(ColumnaLibros.AUTOR)).hasText("Terry Pratchett & Neil Gaiman");

    biblioteca.filtraPorAutor("Good Omens", "Neil Gaiman");

    assertThat(biblioteca.filtro(ColumnaLibros.AUTOR)).hasValue("Neil Gaiman");
    assertThat(biblioteca.titulos()).hasText(new String[] { "Good Omens" });
  }

  @Test
  void filtro_clicBotonIdioma_escribeIdiomaEnFiltroYMuestraSoloSusLibros() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    biblioteca.filtraPorIdiomaDe("La plaça del Diamant");

    assertThat(biblioteca.filtro(ColumnaLibros.IDIOMA)).hasValue("Catalán");
    assertThat(biblioteca.titulos()).hasText(new String[] { "La plaça del Diamant" });
  }

  @ParameterizedTest
  @MethodSource("botonesFiltroConFavoritos")
  void filtro_clicBotonConFavoritosActivos_desactivaFavoritosDeLaColumna(ColumnaLibros columna,
      Consumer<EstadoAplicacionE2E> marcaFavoritos,
      Consumer<SeccionBiblioteca> clicBoton,
      String valorFiltro,
      String parametroFavoritos,
      String[] titulosEsperados) {
    marcaFavoritos.accept(estado());
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.conmuta(columna);
    assertThat(biblioteca.titulos()).hasText(titulosEsperados);
    List<Request> peticiones = registraPeticiones(PATRON_LIBROS);

    clicBoton.accept(biblioteca);

    assertThat(biblioteca.interruptor(columna)).not()
        .isChecked();
    assertThat(biblioteca.filtro(columna)).hasValue(valorFiltro);
    esperaPeticion(peticiones, parametroFavoritos);
    assertThat(biblioteca.titulos()).hasText(titulosEsperados);
  }

  @Test
  void filtro_clicBotonConMismoFiltroYFavoritosActivos_desactivaFavoritosYRecarga() {
    estado().marcaAutoresFavoritos("Frank Herbert");
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.filtra(ColumnaLibros.AUTOR, "Frank Herbert");
    biblioteca.conmuta(ColumnaLibros.AUTOR);
    assertThat(biblioteca.titulos()).hasText(DUNE);
    List<Request> peticiones = registraPeticiones(PATRON_LIBROS);

    biblioteca.filtraPorAutor("Dune", "Frank Herbert");

    assertThat(biblioteca.interruptor(ColumnaLibros.AUTOR)).not()
        .isChecked();
    esperaPeticion(peticiones, "favoritos_autores=false");
  }

  @Test
  void filtro_variosFiltros_combinaCriterios() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.filtra(ColumnaLibros.GENEROS, "ciencia");
    assertThat(biblioteca.titulos()).hasCount(4);

    biblioteca.filtra(ColumnaLibros.AUTOR, "asimov");

    assertThat(biblioteca.titulos()).hasText(new String[] { "Fundación", "Yo, robot" });
  }

  @ParameterizedTest
  @MethodSource("favoritos")
  void favoritos_activarInterruptor_filtraYPersisteAlRecargar(ColumnaLibros columna,
      Consumer<EstadoAplicacionE2E> marcaFavoritos,
      String[] titulosEsperados) {
    marcaFavoritos.accept(estado());
    PaginaPrincipal principal = abreAplicacion();
    SeccionBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.interruptor(columna)).not()
        .isChecked();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.conmuta(columna);

    assertThat(biblioteca.titulos()).hasText(titulosEsperados);
    principal.recarga();
    assertThat(principal.biblioteca()
        .interruptor(columna)).isChecked();
    assertThat(principal.biblioteca()
        .titulos()).hasText(titulosEsperados);
  }

  @Test
  void fechaBase_clicHoy_guardaPreferenciaYOcultaLibrosAnteriores() {
    PaginaPrincipal principal = abreAplicacion();
    SeccionBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);
    LocalDate hoy = LocalDate.now();

    biblioteca.fijaFechaBaseHoy();

    assertThat(principal.notificaciones())
        .containsText("Fecha base " + hoy.format(DateTimeFormatter.ofPattern("d/M/yyyy")) + " almacenada en las preferencias");
    Assertions.assertThat(preferencias().getFechaBase())
        .as("La fecha base se debe guardar en las preferencias")
        .contains(hoy);
    assertThat(biblioteca.titulos()).hasCount(0);
  }

  @Test
  void detalle_libroConDosMagnets_muestraSinopsisDatosYEnlaces() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    biblioteca.abreDetalle(DatosPruebaE2E.TITULO_CON_DOS_MAGNETS);

    Locator detalle = biblioteca.detalle();
    assertThat(detalle).containsText(DatosPruebaE2E.SINOPSIS_CON_DOS_MAGNETS);
    assertThat(detalle).containsText("v.1 - 101 páginas ( Patrick Rothfuss ) - Publicado en 1951");
    assertThat(enlace(detalle, "En ePubLibre")).hasAttribute("href", "https://www.epublibre.org/libro/detalle/" + DatosPruebaE2E.ID_CON_DOS_MAGNETS);
    assertThat(enlace(detalle, "Descarga 1")).hasAttribute("href",
        Pattern.compile("^magnet:\\?xt=urn:btih:0123456789ABCDEF0123456789ABCDEF01234567&dn=EPL_1_El%20nombre%20del%20viento&tr=.+"));
    assertThat(enlace(detalle, "Descarga 2")).hasAttribute("href",
        Pattern.compile("^magnet:\\?xt=urn:btih:89ABCDEF0123456789ABCDEF0123456789ABCDEF&.+"));
  }

  @Test
  void detalle_libroConUnMagnet_muestraUnSoloBotonDeDescarga() {
    SeccionBiblioteca biblioteca = abreBiblioteca();

    biblioteca.abreDetalle("Dune");

    assertThat(enlace(biblioteca.detalle(), "Descarga")).hasText(Pattern.compile("^\\s*Descarga\\s*$"));
  }

  @Test
  void detalle_segundoClic_pliegaElDetalle() {
    SeccionBiblioteca biblioteca = abreBiblioteca();
    biblioteca.abreDetalle("Dune");
    assertThat(biblioteca.detalle()).isVisible();

    biblioteca.abreDetalle("Dune");

    assertThat(biblioteca.detalle()).hasCount(0);
  }

  @Test
  void calibre_integracionHabilitada_muestraColumnasCalibreYDescarte() {
    modificaSumario(CON_CALIBRE);

    SeccionBiblioteca biblioteca = abreBiblioteca();

    assertThat(biblioteca.cabecera(ColumnaLibros.CALIBRE)).isVisible();
    assertThat(biblioteca.cabecera(ColumnaLibros.DESCARTE)).isVisible();
    assertThat(biblioteca.celdas(ColumnaLibros.CALIBRE)).hasCount(15);
  }

  @Test
  void descarte_clicBotonDescartar_guardaPreferenciaYMuestraMensaje() {
    modificaSumario(CON_CALIBRE);
    PaginaPrincipal principal = abreAplicacion();
    SeccionBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.celdas(ColumnaLibros.DESCARTE)).hasCount(15);

    biblioteca.conmutaDescarte("Dune");

    assertThat(principal.notificaciones()).containsText("Dune descartado");
    Assertions.assertThat(preferencias().getDescartadosOcultos())
        .as("El libro descartado se debe guardar en las preferencias")
        .containsExactly(6);
  }

  @Test
  void descarte_libroDescartadoYClicBoton_loVuelveAMostrar() {
    estado().descarta(6);
    modificaSumario(CON_CALIBRE);
    PaginaPrincipal principal = abreAplicacion();
    SeccionBiblioteca biblioteca = principal.biblioteca();
    assertThat(biblioteca.celdas(ColumnaLibros.DESCARTE)).hasCount(15);

    biblioteca.conmutaDescarte("Dune");

    assertThat(principal.notificaciones()).containsText("Dune mostrado");
    Assertions.assertThat(preferencias().getDescartadosOcultos())
        .as("El libro ya no debe constar como descartado")
        .isEmpty();
  }

  @Test
  void descarte_ocultarDescartados_ocultaLosLibrosDescartados() {
    estado().descarta(6);
    modificaSumario(CON_CALIBRE);
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.tabla()
        .fila("Dune")).hasCount(1);

    biblioteca.conmuta(ColumnaLibros.DESCARTE);

    assertThat(biblioteca.tabla()
        .fila("Dune")).hasCount(0);
    assertThat(biblioteca.titulos()).hasCount(15);
  }

  @Test
  void calibre_soloNoEnPropiedad_pideLibrosQueNoTengo() {
    modificaSumario(CON_CALIBRE);
    List<Request> peticiones = registraPeticiones(PATRON_LIBROS);
    SeccionBiblioteca biblioteca = abreBiblioteca();
    assertThat(biblioteca.titulos()).hasCount(15);

    biblioteca.conmuta(ColumnaLibros.CALIBRE);

    assertThat(biblioteca.interruptor(ColumnaLibros.CALIBRE)).isChecked();
    esperaPeticion(peticiones, "solo_no_en_propiedad=true");
  }

  @Test
  void miniaturas_activadas_muestraPortadaEnCadaFila() {
    modificaSumario(Map.of("miniaturasEnTabla", true));

    SeccionBiblioteca biblioteca = abreBiblioteca();

    assertThat(biblioteca.miniaturas()).hasCount(15);
    assertThat(biblioteca.miniaturas()
        .first()).hasAttribute("src", "https://i.imgur.com/portada13.jpg");
  }

  private void esperaPeticion(List<Request> peticiones,
      String parametro) {
    pagina().waitForCondition(() -> peticiones.stream()
        .anyMatch(peticion -> peticion.url()
            .contains(parametro)),
        new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  /**
   * El nombre accesible de los botones incluye el glifo del icono: se busca por
   * subcadena.
   */
  private static Locator enlace(Locator contenedor,
      String nombre) {
    return contenedor.getByRole(AriaRole.LINK, new Locator.GetByRoleOptions().setName(nombre));
  }
}
