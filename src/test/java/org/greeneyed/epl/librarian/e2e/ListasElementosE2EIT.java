package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.assertj.core.api.Assertions;
import org.greeneyed.epl.librarian.e2e.paginas.ColumnaLibros;
import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.Seccion;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionElementos;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Tests e2e de las listas de autores, géneros e idiomas, que comparten
 * comportamiento: listado con el número de libros, ordenación, filtro,
 * favoritos y acceso a los libros de cada elemento.
 */
class ListasElementosE2EIT extends BaseE2E {

  /**
   * Datos esperados de cada lista con la biblioteca de prueba.
   */
  @Getter
  @RequiredArgsConstructor
  enum Lista {

    AUTORES(Seccion.AUTORES, "Solo autores favoritos", "/librarian/preferences/autoresFavoritos", DatosPruebaE2E.TOTAL_AUTORES,
        DatosPruebaE2E.AUTOR_COLECTIVO, "Frank Herbert", "2", DatosPruebaE2E.AUTOR_COLECTIVO, "rod", "Mercè Rodoreda", ColumnaLibros.AUTOR,
        new String[] { "Dune", "El mesías de Dune" }, PreferencesService::getAutoresPreferidos, EstadoAplicacionE2E::marcaAutoresFavoritos),

    GENEROS(Seccion.GENEROS, "Solo géneros favoritos", "/librarian/preferences/generosFavoritos", DatosPruebaE2E.TOTAL_GENEROS, "Ciencia ficción",
        "Ciencia ficción", "4", "Relatos", "infan", "Infantil", ColumnaLibros.GENEROS,
        new String[] { "Dune", "El mesías de Dune", "Fundación", "Yo, robot" }, PreferencesService::getGenerosPreferidos,
        EstadoAplicacionE2E::marcaGenerosFavoritos),

    IDIOMAS(Seccion.IDIOMAS, "Solo idiomas favoritos", "/librarian/preferences/idiomasFavoritos", DatosPruebaE2E.TOTAL_IDIOMAS, "Catalán", "Catalán",
        "2", "Español", "fran", "Francés", ColumnaLibros.IDIOMA, new String[] { "La plaça del Diamant" }, PreferencesService::getIdiomasPreferidos,
        EstadoAplicacionE2E::marcaIdiomasFavoritos);

    private final Seccion seccion;
    private final String interruptorFavoritos;
    private final String rutaFavoritos;
    private final int total;
    private final String primeroPorNombre;
    private final String elemento;
    private final String librosElemento;
    private final String conMasLibros;
    private final String textoFiltro;
    private final String resultadoFiltro;
    private final ColumnaLibros columnaBiblioteca;
    private final String[] novedadesElemento;
    private final Function<PreferencesService, Set<String>> favoritosGuardados;
    private final BiConsumer<EstadoAplicacionE2E, String[]> marcaFavoritos;
  }

  private SeccionElementos abreLista(PaginaPrincipal principal,
      Lista lista) {
    principal.irA(lista.getSeccion());
    return principal.elementos();
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void listado_cargaInicial_muestraElementosOrdenadosPorNombreConNumeroDeLibros(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);

    assertThat(elementos.nombres()).hasCount(lista.getTotal());
    assertThat(elementos.nombres()
        .first()).hasText(lista.getPrimeroPorNombre());
    assertThat(elementos.librosDe(lista.getElemento())).hasText(lista.getLibrosElemento());
    assertThat(elementos.interruptorFavoritos(lista.getInterruptorFavoritos())).not()
        .isChecked();
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void ordenacion_dosClicsEnNumeroDeLibros_muestraPrimeroElQueTieneMas(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.tabla()
        .ordenaPor(SeccionElementos.COLUMNA_LIBROS);
    elementos.tabla()
        .ordenaPor(SeccionElementos.COLUMNA_LIBROS);

    assertThat(elementos.nombres()
        .first()).hasText(lista.getConMasLibros());
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void filtro_textoParcial_muestraSoloCoincidencias(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.filtra(lista.getTextoFiltro());

    assertThat(elementos.nombres()).hasText(new String[] { lista.getResultadoFiltro() });
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void favorito_marcarCasilla_guardaPreferencia(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    pagina().waitForResponse(respuesta -> respuesta.url()
        .endsWith(lista.getRutaFavoritos()) && respuesta.ok(), () -> elementos.conmutaFavorito(lista.getElemento()));

    assertThat(elementos.casillaFavorito(lista.getElemento())).isChecked();
    Assertions.assertThat(lista.getFavoritosGuardados()
        .apply(preferencias()))
        .as("El elemento marcado se debe guardar como favorito")
        .containsExactly(lista.getElemento());
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void favorito_desmarcarCasilla_loQuitaDeFavoritos(Lista lista) {
    lista.getMarcaFavoritos()
        .accept(estado(), new String[] { lista.getElemento() });
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.casillaFavorito(lista.getElemento())).isChecked();

    pagina().waitForResponse(respuesta -> respuesta.url()
        .endsWith(lista.getRutaFavoritos()) && respuesta.ok(), () -> elementos.conmutaFavorito(lista.getElemento()));

    assertThat(elementos.casillaFavorito(lista.getElemento())).not()
        .isChecked();
    Assertions.assertThat(lista.getFavoritosGuardados()
        .apply(preferencias()))
        .as("El elemento desmarcado ya no debe ser favorito")
        .isEmpty();
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void favoritos_activarInterruptor_muestraSoloFavoritos(Lista lista) {
    lista.getMarcaFavoritos()
        .accept(estado(), new String[] { lista.getElemento() });
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.conmutaFavoritos(lista.getInterruptorFavoritos());

    assertThat(elementos.nombres()).hasText(new String[] { lista.getElemento() });
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void dobleClic_elemento_abreBibliotecaFiltradaPorEseElemento(Lista lista) {
    PaginaPrincipal principal = abreAplicacion();
    SeccionElementos elementos = abreLista(principal, lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.abreLibrosDe(lista.getElemento());

    assertThat(principal.opcionMenu(Seccion.BIBLIOTECA)).hasAttribute("aria-expanded", "true");
    assertThat(principal.biblioteca()
        .filtro(lista.getColumnaBiblioteca())).hasValue(lista.getElemento());
    assertThat(principal.biblioteca()
        .titulos()).hasText(lista.getNovedadesElemento());
  }
}
