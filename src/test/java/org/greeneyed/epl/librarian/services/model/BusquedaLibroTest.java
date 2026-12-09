package org.greeneyed.epl.librarian.services.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.BibliotecaService.AUTOR_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.BOOK_ORDERING;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.googlecode.cqengine.query.Query;
import com.googlecode.cqengine.query.logical.And;
import com.googlecode.cqengine.query.simple.All;
import com.googlecode.cqengine.query.simple.StringContains;

/**
 * Tests unitarios de la construcción de consultas de {@link BusquedaLibro} y
 * {@link BusquedaElemento}.
 */
class BusquedaLibroTest {

  private PreferencesService preferencesService;
  private BibliotecaService bibliotecaService;

  @BeforeEach
  void setUp() {
    preferencesService = mock(PreferencesService.class);
    bibliotecaService = mock(BibliotecaService.class);
  }

  private BusquedaLibro busqueda(String filtroTitulo,
      String filtroAutor,
      LocalDate filtroFecha,
      boolean soloAutoresFavoritos,
      Boolean soloNoEnPropiedad,
      Boolean ocultarDescartados) {
    return new BusquedaLibro(bibliotecaService, 1, 10, BOOK_ORDERING.POR_TITULO, false, filtroTitulo, null, filtroAutor, null, null, filtroFecha,
        soloAutoresFavoritos, false, false, soloNoEnPropiedad, ocultarDescartados);
  }

  @Test
  void getQuery_sinFiltros_devuelveConsultaTodos() {
    Query<Libro> query = busqueda(null, null, null, false, null, null).getQuery(preferencesService);

    assertThat(query).as("Sin filtros se deben devolver todos los libros")
        .isInstanceOf(All.class);
  }

  @Test
  void getQuery_unFiltro_devuelveConsultaSimple() {
    Query<Libro> query = busqueda("Viento", null, null, false, null, null).getQuery(preferencesService);

    assertThat(query).as("Con un solo filtro se debe devolver una consulta 'contains'")
        .isInstanceOf(StringContains.class);
  }

  @Test
  void getQuery_variosFiltros_devuelveConsultaAnd() {
    Query<Libro> query = busqueda("viento", "rothfuss", LocalDate.of(2000, 1, 1), false, Boolean.TRUE, Boolean.TRUE).getQuery(preferencesService);

    assertThat(query).as("Con varios filtros se deben combinar con 'and'")
        .isInstanceOf(And.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "   " })
  void getPartialQuery_criterioEnBlanco_devuelveNulo(String criterio) {
    assertThat(BusquedaLibro.getPartialQuery(criterio, Libro.LIBRO_TITULO)).as("Un criterio en blanco no debe generar consulta")
        .isNull();
  }

  @Test
  void getPartialQuery_criterioConAcentos_normalizaCriterio() {
    Query<Libro> query = BusquedaLibro.getPartialQuery("  Àngel ", Libro.LIBRO_TITULO);

    assertThat(query).as("La consulta debe usar el criterio normalizado")
        .isInstanceOfSatisfying(StringContains.class, contains -> assertThat(contains.getValue()).isEqualTo("angel"));
  }

  @Test
  void getNoEnCalibreQuery_segunIndicador_devuelveConsultaSoloSiEsCierto() {
    assertThat(busqueda(null, null, null, false, null, null).getNoEnCalibreQuery()).as("Indicador nulo")
        .isNull();
    assertThat(busqueda(null, null, null, false, Boolean.FALSE, null).getNoEnCalibreQuery()).as("Indicador falso")
        .isNull();
    assertThat(busqueda(null, null, null, false, Boolean.TRUE, null).getNoEnCalibreQuery()).as("Indicador cierto")
        .isNotNull();
  }

  @Test
  void getNoDescartadosQuery_segunIndicador_devuelveConsultaSoloSiEsCierto() {
    assertThat(busqueda(null, null, null, false, null, null).getNoDescartadosQuery()).as("Indicador nulo")
        .isNull();
    assertThat(busqueda(null, null, null, false, null, Boolean.TRUE).getNoDescartadosQuery()).as("Indicador cierto")
        .isNotNull();
  }

  @Test
  void getAutoresFavoritosQuery_sinAutoresPreferidos_devuelveNulo() {
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(false);

    assertThat(busqueda(null, null, null, true, null, null).getAutoresFavoritosQuery(preferencesService))
        .as("Sin autores preferidos no se debe aplicar el filtro")
        .isNull();
  }

  @Test
  void getAutoresFavoritosQuery_conPreferidosPeroSinMarcar_devuelveNulo() {
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(true);

    assertThat(busqueda(null, null, null, false, null, null).getAutoresFavoritosQuery(preferencesService))
        .as("Si no se pide filtrar por favoritos no se debe aplicar el filtro")
        .isNull();
  }

  @Test
  void getQueryOptions_segunOrden_devuelveOpcionesCorrespondientes() {
    assertThat(busqueda(null, null, null, false, null, null).getQueryOptions()).as("Orden ascendente")
        .isSameAs(BOOK_ORDERING.POR_TITULO.getQueryOptionsAscending());
    BusquedaLibro inverso = new BusquedaLibro(bibliotecaService, 1, 10, BOOK_ORDERING.POR_TITULO, true, null, null, null, null, null, null, false,
        false, false, null, null);
    assertThat(inverso.getQueryOptions()).as("Orden descendente")
        .isSameAs(BOOK_ORDERING.POR_TITULO.getQueryOptionsDescending());
  }

  @Test
  void getQuery_busquedaElementoSinFiltro_devuelveConsultaTodos() {
    BusquedaElemento<Autor> busqueda = new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, false, " ");

    assertThat(busqueda.getQuery()).as("Sin filtro se deben devolver todos los elementos")
        .isInstanceOf(All.class);
  }

  @Test
  void getQuery_busquedaElementoConFiltro_devuelveConsultaContains() {
    BusquedaElemento<Autor> busqueda = new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_LIBROS, true, false, "Mercè");

    assertThat(busqueda.getQuery()).as("Con filtro se debe devolver una consulta 'contains'")
        .isInstanceOf(StringContains.class);
    assertThat(busqueda.getQueryOptions()).as("Orden descendente por libros")
        .isSameAs(AUTOR_ORDERING.POR_LIBROS.getQueryOptionsDescending());
  }
}
