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
 * Tests unitaris de la construcció de consultes de {@link BusquedaLibro} i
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
  void getQuery_senseFiltres_retornaConsultaTots() {
    Query<Libro> query = busqueda(null, null, null, false, null, null).getQuery(preferencesService);

    assertThat(query).as("Sense filtres s'han de retornar tots els llibres")
        .isInstanceOf(All.class);
  }

  @Test
  void getQuery_unFiltre_retornaConsultaSimple() {
    Query<Libro> query = busqueda("Viento", null, null, false, null, null).getQuery(preferencesService);

    assertThat(query).as("Amb un sol filtre s'ha de retornar una consulta 'contains'")
        .isInstanceOf(StringContains.class);
  }

  @Test
  void getQuery_diversosFiltres_retornaConsultaAnd() {
    Query<Libro> query = busqueda("viento", "rothfuss", LocalDate.of(2000, 1, 1), false, Boolean.TRUE, Boolean.TRUE).getQuery(preferencesService);

    assertThat(query).as("Amb diversos filtres s'ha de combinar amb 'and'")
        .isInstanceOf(And.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "   " })
  void getPartialQuery_criteriEnBlanc_retornaNul(String criteri) {
    assertThat(BusquedaLibro.getPartialQuery(criteri, Libro.LIBRO_TITULO)).as("Un criteri en blanc no ha de generar consulta")
        .isNull();
  }

  @Test
  void getPartialQuery_criteriAmbAccents_normalitzaCriteri() {
    Query<Libro> query = BusquedaLibro.getPartialQuery("  Àngel ", Libro.LIBRO_TITULO);

    assertThat(query).as("La consulta ha de fer servir el criteri normalitzat")
        .isInstanceOfSatisfying(StringContains.class, contains -> assertThat(contains.getValue()).isEqualTo("angel"));
  }

  @Test
  void getNoEnCalibreQuery_segonsIndicador_retornaConsultaNomesSiEsCert() {
    assertThat(busqueda(null, null, null, false, null, null).getNoEnCalibreQuery()).as("Indicador nul")
        .isNull();
    assertThat(busqueda(null, null, null, false, Boolean.FALSE, null).getNoEnCalibreQuery()).as("Indicador fals")
        .isNull();
    assertThat(busqueda(null, null, null, false, Boolean.TRUE, null).getNoEnCalibreQuery()).as("Indicador cert")
        .isNotNull();
  }

  @Test
  void getNoDescartadosQuery_segonsIndicador_retornaConsultaNomesSiEsCert() {
    assertThat(busqueda(null, null, null, false, null, null).getNoDescartadosQuery()).as("Indicador nul")
        .isNull();
    assertThat(busqueda(null, null, null, false, null, Boolean.TRUE).getNoDescartadosQuery()).as("Indicador cert")
        .isNotNull();
  }

  @Test
  void getAutoresFavoritosQuery_senseAutorsPreferits_retornaNul() {
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(false);

    assertThat(busqueda(null, null, null, true, null, null).getAutoresFavoritosQuery(preferencesService))
        .as("Sense autors preferits no s'ha d'aplicar el filtre")
        .isNull();
  }

  @Test
  void getAutoresFavoritosQuery_ambPreferitsPeroSenseMarcar_retornaNul() {
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(true);

    assertThat(busqueda(null, null, null, false, null, null).getAutoresFavoritosQuery(preferencesService))
        .as("Si no es demana filtrar per favorits no s'ha d'aplicar el filtre")
        .isNull();
  }

  @Test
  void getQueryOptions_segonsOrdre_retornaOpcionsCorresponents() {
    assertThat(busqueda(null, null, null, false, null, null).getQueryOptions()).as("Ordre ascendent")
        .isSameAs(BOOK_ORDERING.POR_TITULO.getQueryOptionsAscending());
    BusquedaLibro invers = new BusquedaLibro(bibliotecaService, 1, 10, BOOK_ORDERING.POR_TITULO, true, null, null, null, null, null, null, false,
        false, false, null, null);
    assertThat(invers.getQueryOptions()).as("Ordre descendent")
        .isSameAs(BOOK_ORDERING.POR_TITULO.getQueryOptionsDescending());
  }

  @Test
  void getQuery_busquedaElementSenseFiltre_retornaConsultaTots() {
    BusquedaElemento<Autor> busqueda = new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, false, " ");

    assertThat(busqueda.getQuery()).as("Sense filtre s'han de retornar tots els elements")
        .isInstanceOf(All.class);
  }

  @Test
  void getQuery_busquedaElementAmbFiltre_retornaConsultaContains() {
    BusquedaElemento<Autor> busqueda = new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_LIBROS, true, false, "Mercè");

    assertThat(busqueda.getQuery()).as("Amb filtre s'ha de retornar una consulta 'contains'")
        .isInstanceOf(StringContains.class);
    assertThat(busqueda.getQueryOptions()).as("Ordre descendent per llibres")
        .isSameAs(AUTOR_ORDERING.POR_LIBROS.getQueryOptionsDescending());
  }
}
