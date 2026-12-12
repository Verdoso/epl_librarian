package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.DatosLibro;
import org.greeneyed.epl.librarian.model.Genero;
import org.greeneyed.epl.librarian.model.Idioma;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.model.Pagina;
import org.greeneyed.epl.librarian.model.Pais;
import org.greeneyed.epl.librarian.model.Sumario;
import org.greeneyed.epl.librarian.services.BibliotecaService.AUTOR_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.BOOK_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.GENERO_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.IDIOMA_ORDERING;
import org.greeneyed.epl.librarian.services.CalibreService.CALIBRE_LANGUAGE;
import org.greeneyed.epl.librarian.services.CalibreService.TriFunction;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.greeneyed.epl.librarian.services.model.BusquedaElemento;
import org.greeneyed.epl.librarian.services.model.BusquedaLibro;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre.LIBRO_CALIBRE_ORDERING;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Tests unitarios de {@link BibliotecaService} con una biblioteca pequeña en
 * memoria.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BibliotecaServiceTest {

  private static final String UUID_GOOD_OMENS = "0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4";

  private static final LocalDateTime FECHA_ACTUALIZACION = LocalDateTime.of(2024, 1, 15, 10, 30);

  @Mock
  private PreferencesService preferencesService;

  @Mock
  private CalibreService calibreService;

  @Mock
  private VersionService versionService;

  @Mock
  private DatosLibroService datosLibroService;

  @Mock
  private ApplicationEventPublisher publicadorEventos;

  private BibliotecaService bibliotecaService;

  @BeforeEach
  void setUp() {
    bibliotecaService = new BibliotecaService(Mappers.getMapper(MapperService.class), preferencesService, calibreService, versionService,
        datosLibroService, publicadorEventos);
    bibliotecaService.postConstruct();
  }

  private static LibroCSV creaLibroCSV(int id,
      String titulo,
      String autor,
      String generos,
      String idioma) {
    LibroCSV libroCSV = new LibroCSV();
    libroCSV.setId(id);
    libroCSV.setTitulo(titulo);
    libroCSV.setAutor(autor);
    libroCSV.setGeneros(generos);
    libroCSV.setIdioma(idioma);
    return libroCSV;
  }

  private static List<LibroCSV> librosDePrueba() {
    return List.of(creaLibroCSV(1, "El nombre del viento", "Patrick Rothfuss", "Fantasía,Novela", "Español"),
        creaLibroCSV(2, "El temor de un hombre sabio", "Patrick Rothfuss", "Fantasía", "Español"),
        creaLibroCSV(3, "Good Omens", "Terry Pratchett & Neil Gaiman", "Humor", "Inglés"),
        creaLibroCSV(4, "Mirall trencat", "Mercè Rodoreda", "Novela", "Catalán"));
  }

  private void cargaBiblioteca() {
    bibliotecaService.update(new UpdateSpec(FECHA_ACTUALIZACION, librosDePrueba(), true));
  }

  private void cargaBibliotecaConCalibre(Set<Integer> idsEnCalibre) {
    when(calibreService.updateLibros(any())).thenReturn(librosCalibreConIds(idsEnCalibre));
    cargaBiblioteca();
  }

  private static List<LibroCalibre> librosCalibreConIds(Set<Integer> idsEpl) {
    return idsEpl.stream()
        .map(id -> new LibroCalibre(id, "Libro " + id, "Autor", "Español", List.of(id)))
        .toList();
  }

  private BusquedaLibro busqueda(int numeroPagina,
      int porPagina,
      boolean reversed,
      String filtroTitulo,
      String filtroAutor) {
    return new BusquedaLibro(bibliotecaService, numeroPagina, porPagina, BOOK_ORDERING.POR_TITULO, reversed, filtroTitulo, null, filtroAutor, null,
        null, null, false, false, false, null, null);
  }

  private BusquedaLibro busquedaConFlags(boolean soloAutoresFavoritos,
      Boolean soloNoEnPropiedad,
      Boolean ocultarDescartados) {
    return new BusquedaLibro(bibliotecaService, 1, 10, BOOK_ORDERING.POR_TITULO, false, null, null, null, null, null, null, soloAutoresFavoritos,
        false, false, soloNoEnPropiedad, ocultarDescartados);
  }

  private BusquedaLibro busquedaPorGenero(String filtroGenero) {
    return new BusquedaLibro(bibliotecaService, 1, 10, BOOK_ORDERING.POR_TITULO, false, null, null, null, filtroGenero, null, null, false, false,
        false, null, null);
  }

  private static List<Integer> ids(Pagina<Libro> pagina) {
    return pagina.getResults()
        .stream()
        .map(Libro::getId)
        .toList();
  }

  @Test
  void update_librosValidos_cargaLibrosAutoresGenerosEIdiomas() {
    cargaBiblioteca();

    assertThat(bibliotecaService.getLibreria()).as("Se deberían cargar todos los libros")
        .hasSize(4);
    assertThat(bibliotecaService.getAutores()).as("Los autores se deben separar y deduplicar")
        .extracting(Autor::getNombre, Autor::getLibros)
        .containsExactlyInAnyOrder(tuple("Patrick Rothfuss", 2), tuple("Terry Pratchett", 1), tuple("Neil Gaiman", 1), tuple("Mercè Rodoreda", 1));
    assertThat(bibliotecaService.getGeneros()).as("Los géneros se deben separar y contar")
        .extracting(Genero::getNombre, Genero::getLibros)
        .containsExactlyInAnyOrder(tuple("Fantasía", 2), tuple("Novela", 2), tuple("Humor", 1));
    assertThat(bibliotecaService.getIdiomas()).as("Los idiomas se deben contar")
        .extracting(Idioma::getNombre, Idioma::getLibros)
        .containsExactlyInAnyOrder(tuple("Español", 2), tuple("Inglés", 1), tuple("Catalán", 1));
  }

  @Test
  void update_conPreferencias_marcaFavoritosYDescartados() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss"));
    when(preferencesService.getGenerosPreferidos()).thenReturn(Set.of("Humor"));
    when(preferencesService.getIdiomasPreferidos()).thenReturn(Set.of("Catalán"));
    when(preferencesService.getDescartadosOcultos()).thenReturn(Set.of(3));

    cargaBiblioteca();

    assertThat(bibliotecaService.getAutores()).as("Solo el autor preferido debe ser favorito")
        .filteredOn(Autor::getFavorito)
        .extracting(Autor::getNombre)
        .containsExactly("Patrick Rothfuss");
    assertThat(bibliotecaService.getGeneros()).as("Solo el género preferido debe ser favorito")
        .filteredOn(Genero::getFavorito)
        .extracting(Genero::getNombre)
        .containsExactly("Humor");
    assertThat(bibliotecaService.getIdiomas()).as("Solo el idioma preferido debe ser favorito")
        .filteredOn(Idioma::getFavorito)
        .extracting(Idioma::getNombre)
        .containsExactly("Catalán");
    assertThat(bibliotecaService.getLibreria()).as("Solo el libro descartado debe estar descartado")
        .filteredOn(Libro::getDescartado)
        .extracting(Libro::getId)
        .containsExactly(3);
  }

  @Test
  void paginaLibros_sinFiltros_devuelvePrimeraPaginaOrdenadaPorTitulo() {
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 3, false, null, null));

    assertThat(pagina.getTotal()).as("El total debe incluir todos los libros")
        .isEqualTo(4);
    assertThat(ids(pagina)).as("La primera página debe contener los tres primeros títulos")
        .containsExactly(1, 2, 3);
  }

  @Test
  void paginaLibros_segundaPagina_devuelveLibrosRestantes() {
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(2, 3, false, null, null));

    assertThat(pagina.getTotal()).as("El total no depende de la página")
        .isEqualTo(4);
    assertThat(ids(pagina)).as("La segunda página debe contener el libro restante")
        .containsExactly(4);
  }

  @Test
  void paginaLibros_ordenInverso_devuelveTitulosDescendentes() {
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 10, true, null, null));

    assertThat(ids(pagina)).as("El orden inverso debe devolver los títulos de forma descendente")
        .containsExactly(4, 3, 2, 1);
  }

  @Test
  void paginaLibros_filtroTituloSinAcentos_devuelveCoincidencias() {
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 10, false, "VIENTO", null));

    assertThat(ids(pagina)).as("El filtro de título no debe distinguir mayúsculas")
        .containsExactly(1);
  }

  @Test
  void paginaLibros_filtroAutorConAcentos_devuelveCoincidencias() {
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 10, false, null, "mercè"));

    assertThat(ids(pagina)).as("El filtro de autor no debe distinguir acentos")
        .containsExactly(4);
  }

  @Test
  void paginaLibros_cualquierBusqueda_guardaMarcadosEnLasPreferencias() {
    cargaBiblioteca();

    bibliotecaService.paginaLibros(busquedaConFlags(true, Boolean.TRUE, Boolean.FALSE));

    verify(preferencesService).actualizarAutoresPreferidosMarcado(true);
    verify(preferencesService).actualizarGenerosPreferidosMarcado(false);
    verify(preferencesService).actualizarIdiomasPreferidosMarcado(false);
    verify(preferencesService).actualizarDescartadosOcultosMarcado(Boolean.FALSE);
    verify(preferencesService).actualizarSoloNoEnPropiedadMarcado(Boolean.TRUE);
  }

  @Test
  void paginaLibros_ocultarDescartados_excluyeLibrosDescartados() {
    cargaBiblioteca();
    bibliotecaService.setDescarte(1, true);

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaConFlags(false, null, Boolean.TRUE));

    assertThat(ids(pagina)).as("Los libros descartados no se deben mostrar")
        .containsExactly(2, 3, 4);
  }

  @Test
  void setDescarte_descartarYRecuperar_actualizaEstadoDelLibro() {
    cargaBiblioteca();

    bibliotecaService.setDescarte(2, true);
    bibliotecaService.setDescarte(2, false);

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaConFlags(false, null, Boolean.TRUE));
    assertThat(ids(pagina)).as("Un libro recuperado se debe volver a mostrar")
        .containsExactly(1, 2, 3, 4);
  }

  @Test
  void paginaLibros_soloNoEnPropiedad_excluyeLibrosDeCalibre() {
    cargaBibliotecaConCalibre(Set.of(1));

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaConFlags(false, Boolean.TRUE, null));

    assertThat(ids(pagina)).as("Los libros de Calibre no se deben mostrar")
        .containsExactly(2, 3, 4);
  }

  @Test
  void paginaLibros_soloAutoresFavoritos_devuelveSoloLibrosDeAutoresFavoritos() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss"));
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(true);
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaConFlags(true, null, null));

    assertThat(ids(pagina)).as("Solo se deben mostrar libros de autores favoritos")
        .containsExactly(1, 2);
  }

  @Test
  void paginaLibros_soloAutoresFavoritosSinPreferidos_ignoraFiltro() {
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(false);
    cargaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaConFlags(true, null, null));

    assertThat(pagina.getTotal()).as("Sin autores preferidos, el filtro no se debe aplicar")
        .isEqualTo(4);
  }

  @Test
  void paginaAutor_filtroNombre_devuelveAutoresCoincidentesConFavorito() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Terry Pratchett"));
    cargaBiblioteca();

    Pagina<Autor> pagina = bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, false, "PRATCH"));

    assertThat(pagina.getTotal()).as("Solo un autor coincide con el filtro")
        .isEqualTo(1);
    assertThat(pagina.getResults()
        .get(0)
        .getFavorito()).as("El autor se debe marcar como favorito según las preferencias")
        .isTrue();
  }

  @Test
  void paginaAutor_soloFavoritos_devuelveSoloFavoritos() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Mercè Rodoreda"));
    cargaBiblioteca();

    Pagina<Autor> pagina = bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, true, null));

    assertThat(pagina.getTotal()).as("Solo hay un autor favorito")
        .isEqualTo(1);
    assertThat(pagina.getResults()).extracting(Autor::getNombre)
        .as("El único resultado debe ser el autor favorito")
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void actualizaAutoresPreferidos_favoritoEliminado_desmarcaAutor() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss", "Mercè Rodoreda"));
    cargaBiblioteca();

    bibliotecaService.actualizaAutoresPreferidos(Set.of("Mercè Rodoreda"));

    assertThat(bibliotecaService.getAutores()).filteredOn(Autor::getFavorito)
        .extracting(Autor::getNombre)
        .as("Un autor eliminado de favoritos se debe desmarcar")
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void actualizaIdiomasYGenerosFavoritos_favoritosEliminados_desmarcaElementos() {
    when(preferencesService.getIdiomasPreferidos()).thenReturn(Set.of("Catalán"));
    when(preferencesService.getGenerosPreferidos()).thenReturn(Set.of("Humor"));
    cargaBiblioteca();

    bibliotecaService.actualizaIdiomasFavoritos(Set.of());
    bibliotecaService.actualizaGenerosFavoritos(Set.of("Novela"));

    assertThat(bibliotecaService.getIdiomas()).filteredOn(Idioma::getFavorito)
        .as("Ningún idioma debe quedar como favorito")
        .isEmpty();
    assertThat(bibliotecaService.getGeneros()).filteredOn(Genero::getFavorito)
        .extracting(Genero::getNombre)
        .as("Solo el nuevo género favorito debe estar marcado")
        .containsExactly("Novela");
  }

  @Test
  void paginaLibros_soloAutoresFavoritosTrasEliminarFavorito_noDevuelveLibrosDelAutorEliminado() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss"));
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(true);
    cargaBiblioteca();
    bibliotecaService.actualizaAutoresPreferidos(Set.of("Mercè Rodoreda"));

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaConFlags(true, null, null));

    assertThat(ids(pagina)).as("El índice de favoritos debe reflejar el autor eliminado")
        .containsExactly(4);
  }

  @Test
  void paginaAutor_consulta_noModificaEstadoDeFavorito() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Mercè Rodoreda"));
    cargaBiblioteca();

    bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, false, null));

    assertThat(bibliotecaService.getAutores()).filteredOn(Autor::getFavorito)
        .extracting(Autor::getNombre)
        .as("Consultar autores no debe cambiar cuáles son favoritos")
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void update_librosSinAutorNiIdioma_cargaBibliotecaEntera() {
    LibroCSV sinAutorNiIdioma = creaLibroCSV(5, "Anónimo", null, null, null);
    List<LibroCSV> libros = new ArrayList<>(librosDePrueba());
    libros.add(sinAutorNiIdioma);

    bibliotecaService.update(new UpdateSpec(FECHA_ACTUALIZACION, libros, true));

    assertThat(bibliotecaService.getLibreria()).as("Todos los libros se deben cargar")
        .hasSize(5);
    assertThat(bibliotecaService.getAutores()).as("Los libros sin autor no deben añadir autores")
        .hasSize(4);
    assertThat(bibliotecaService.getIdiomas()).as("Los libros sin idioma no deben añadir idiomas")
        .hasSize(3);
    assertThat(bibliotecaService.getGeneros()).as("Los libros sin género no deben añadir géneros")
        .hasSize(3);
  }

  @Test
  void paginaGenero_ordenadoPorLibrosDescendente_devuelveMasPopularesPrimero() {
    cargaBiblioteca();

    Pagina<Genero> pagina = bibliotecaService.paginaGenero(new BusquedaElemento<>(1, 1, GENERO_ORDERING.POR_LIBROS, true, false, null));

    assertThat(pagina.getTotal()).as("El total debe incluir todos los géneros")
        .isEqualTo(3);
    assertThat(pagina.getResults()
        .get(0)
        .getLibros()).as("El primer género debe ser uno de los que tienen más libros")
        .isEqualTo(2);
  }

  @Test
  void paginaIdioma_ordenadoPorNombre_devuelveIdiomasAlfabeticos() {
    cargaBiblioteca();

    Pagina<Idioma> pagina = bibliotecaService.paginaIdioma(new BusquedaElemento<>(1, 10, IDIOMA_ORDERING.POR_IDIOMA, false, false, null));

    assertThat(pagina.getResults()).extracting(Idioma::getNombre)
        .as("Los idiomas se deben ordenar por el nombre normalizado")
        .containsExactly("Catalán", "Español", "Inglés");
  }

  @Test
  void getSumario_bibliotecaCargada_devuelveContadoresYConfiguracion() {
    when(versionService.getLatestVersion()).thenReturn("9.9.9");
    when(calibreService.isEnabled()).thenReturn(true);
    when(preferencesService.eplReloadEnabled()).thenReturn(true);
    when(preferencesService.thumbnailsInMain()).thenReturn(false);
    cargaBiblioteca();

    Sumario sumario = bibliotecaService.getSumario();

    assertThat(sumario.getLibros()).as("Número de libros")
        .isEqualTo(4);
    assertThat(sumario.getIdiomas()).as("Número de idiomas")
        .isEqualTo(3);
    assertThat(sumario.getAutores()).as("El sumario debe contar los autores individuales, separando las coautorías")
        .isEqualTo(4);
    assertThat(sumario.getGeneros()).as("Número de géneros")
        .isEqualTo(3);
    assertThat(sumario.getLatestVersion()).as("Última versión publicada")
        .isEqualTo("9.9.9");
    assertThat(sumario.isIntegracionCalibreHabilitada()).as("Integración con Calibre")
        .isTrue();
    assertThat(sumario.isRecargaEPLHabilitada()).as("Recarga de EPL")
        .isTrue();
    assertThat(sumario.isMiniaturasEnTabla()).as("Miniaturas en la tabla")
        .isFalse();
  }

  @Test
  void paginaLibros_filtroGeneroParcial_devuelveLibrosConGeneroCoincidente() {
    cargaBiblioteca();

    assertThat(ids(bibliotecaService.paginaLibros(busquedaPorGenero("NOVEL")))).as("El filtro debe encontrar el género por subcadena")
        .containsExactly(1, 4);
  }

  @Test
  void paginaLibros_filtroGeneroEntreDosGeneros_noDevuelveResultados() {
    cargaBiblioteca();

    assertThat(ids(bibliotecaService.paginaLibros(busquedaPorGenero("ianov")))).as("El filtro no debe coincidir a caballo entre dos géneros")
        .isEmpty();
  }

  @Test
  void getSumario_generosConEspacios_cuentaGenerosSinDuplicados() {
    bibliotecaService.update(new UpdateSpec(FECHA_ACTUALIZACION,
        List.of(creaLibroCSV(1, "A", "Autor", "Fantasía, Novela", "Español"), creaLibroCSV(2, "B", "Autor", "Novela", "Español ")), true));

    Sumario sumario = bibliotecaService.getSumario();

    assertThat(sumario.getGeneros()).as("Los géneros con espacios no se deben contar dos veces")
        .isEqualTo(2);
    assertThat(sumario.getIdiomas()).as("Los idiomas con espacios no se deben contar dos veces")
        .isEqualTo(1);
  }

  @Test
  void getSumario_versionDisponibleMasTarde_recalculaSumario() {
    cargaBiblioteca();
    assertThat(bibliotecaService.getSumario()
        .getLatestVersion()).as("Antes de comprobar la versión no hay ninguna")
        .isNull();

    when(versionService.getLatestVersion()).thenReturn("2.0.0");

    assertThat(bibliotecaService.getSumario()
        .getLatestVersion()).as("Cuando llega la versión, el sumario se debe actualizar")
        .isEqualTo("2.0.0");
  }

  @Test
  void getSumario_llamadasRepetidas_devuelveMismaInstanciaHastaActualizar() {
    cargaBiblioteca();

    Sumario primero = bibliotecaService.getSumario();

    assertThat(bibliotecaService.getSumario()).as("El sumario se debe reutilizar mientras no haya cambios")
        .isSameAs(primero);
    cargaBiblioteca();
    assertThat(bibliotecaService.getSumario()).as("Después de actualizar, el sumario se debe recalcular")
        .isNotSameAs(primero);
  }

  @Test
  void getTopAutores_librosEnCalibre_devuelveAutoresOrdenadosPorLibros() {
    cargaBibliotecaConCalibre(Set.of(1, 2, 3));

    Pagina<Autor> top = bibliotecaService.getTopAutores(2);

    assertThat(top.getResults()).extracting(Autor::getNombre, Autor::getLibros)
        .as("Se deben devolver los autores con más libros en Calibre")
        .containsExactly(tuple("Patrick Rothfuss", 2), tuple("Terry Pratchett", 1));
    assertThat(top.getTotal()).as("El total coincide con los resultados devueltos")
        .isEqualTo(2);
  }

  @Test
  void getTopAutores_autorIndeterminado_excluyeAutorIndeterminado() {
    when(calibreService.updateLibros(any())).thenReturn(librosCalibreConIds(Set.of(10)));
    bibliotecaService.update(new UpdateSpec(FECHA_ACTUALIZACION, List.of(creaLibroCSV(10, "Antología", "AA. VV.", "Relatos", "Español")), true));

    assertThat(bibliotecaService.getTopAutores(10)
        .getResults()).as("El autor 'AA. VV.' no debe aparecer en el ranking")
        .isEmpty();
  }

  @Test
  void getTopIdiomas_librosEnCalibre_excluyeIdiomasSinLibros() {
    cargaBibliotecaConCalibre(Set.of(1, 2, 3));

    assertThat(bibliotecaService.getTopIdiomas(10)
        .getResults()).extracting(Idioma::getNombre, Idioma::getLibros)
        .as("Solo se deben devolver idiomas con libros en Calibre")
        .containsExactly(tuple("Español", 2), tuple("Inglés", 1));
  }

  @Test
  void getTopGeneros_librosEnCalibre_devuelveGenerosOrdenados() {
    cargaBibliotecaConCalibre(Set.of(1, 2, 3));

    assertThat(bibliotecaService.getTopGeneros(10)
        .getResults()).extracting(Genero::getNombre, Genero::getLibros)
        .as("Los géneros se ordenan por libros y nombre de forma descendente")
        .containsExactly(tuple("Fantasía", 2), tuple("Novela", 1), tuple("Humor", 1));
  }

  @Test
  void updateCalibre_libroYaNoEstaEnCalibre_desmarcaLibro() {
    cargaBibliotecaConCalibre(Set.of(1));
    when(calibreService.updateLibros(any())).thenReturn(librosCalibreConIds(Set.of(2)));

    bibliotecaService.updateCalibre(true);

    assertThat(bibliotecaService.getLibreria()).filteredOn(Libro::getInCalibre)
        .extracting(Libro::getId)
        .as("Solo el libro presente ahora en Calibre debe estar marcado")
        .containsExactly(2);
  }

  @Test
  void updateCalibre_busquedaPorTituloYAutores_encuentraLibroIgnorandoPuntuacionYOrden() {
    cargaBiblioteca();
    AtomicReference<List<Integer>> encontrados = new AtomicReference<>();
    when(calibreService.updateLibros(any())).thenAnswer(invocation -> {
      TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> busqueda = invocation.getArgument(0);
      encontrados.set(busqueda.apply("Good-Omens.", "Neil Gaiman & Terry Pratchett", CALIBRE_LANGUAGE.eng));
      return List.of(new LibroCalibre(1, "Good-Omens.", "Neil Gaiman & Terry Pratchett", "Inglés", encontrados.get()));
    });

    bibliotecaService.updateCalibre(false);

    assertThat(encontrados.get()).as("La búsqueda debe ignorar la puntuación del título y el orden de los autores")
        .containsExactly(3);
  }

  @Test
  void updateCalibre_idiomaDiferente_noEncuentraLibro() {
    cargaBiblioteca();
    AtomicReference<List<Integer>> encontrados = new AtomicReference<>(List.of(-1));
    when(calibreService.updateLibros(any())).thenAnswer(invocation -> {
      TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> busqueda = invocation.getArgument(0);
      encontrados.set(busqueda.apply("Good Omens", "Terry Pratchett & Neil Gaiman", CALIBRE_LANGUAGE.spa));
      return List.<LibroCalibre>of();
    });

    bibliotecaService.updateCalibre(false);

    assertThat(encontrados.get()).as("Si el idioma no coincide, la búsqueda no debe encontrar nada")
        .isNull();
  }

  private void cargaBibliotecaConLibrosCalibre() {
    when(calibreService.updateLibros(any()))
        .thenReturn(List.of(new LibroCalibre(1, "Good Omens", "Terry Pratchett & Neil Gaiman", "Inglés", List.of(3)).withUuid(UUID_GOOD_OMENS),
            new LibroCalibre(2, "Ánimo, libro propio", "Autora Desconocida", "Español", List.of()),
            new LibroCalibre(3, "Borrado de EPL", "Otro Autor", "Español", List.of(999))));
    cargaBiblioteca();
  }

  private static BusquedaLibroCalibre busquedaCalibre(LIBRO_CALIBRE_ORDERING orden,
      boolean reversed,
      String filtroTitulo,
      boolean soloNoEnBiblioteca) {
    return new BusquedaLibroCalibre(1, 10, orden, reversed, filtroTitulo, null, null, null, null, soloNoEnBiblioteca, false, false, false, false);
  }

  private static List<Integer> idsCalibre(Pagina<LibroCalibre> pagina) {
    return pagina.getResults()
        .stream()
        .map(LibroCalibre::getIdCalibre)
        .toList();
  }

  @Test
  void paginaLibrosCalibre_librosEnCalibre_marcaLosQueEstanEnBiblioteca() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, false));

    assertThat(pagina.getResults()).extracting(LibroCalibre::getIdCalibre, LibroCalibre::isEnBiblioteca)
        .as("Se deben devolver todos los libros de Calibre ordenados por título, marcando solo los que están en EPL")
        .containsExactly(tuple(2, false), tuple(3, false), tuple(1, true));
    assertThat(pagina.getTotal()).as("Total de libros de Calibre")
        .isEqualTo(3);
  }

  @Test
  void paginaLibrosCalibre_soloNoEnBiblioteca_excluyeLosDeLaBiblioteca() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, true));

    assertThat(idsCalibre(pagina)).as("Solo deben quedar los libros que no están en la biblioteca de EPL")
        .containsExactly(2, 3);
  }

  @Test
  void paginaLibrosCalibre_filtroTituloSinAcentos_encuentraLibroConAcentos() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, "ANIMO", false));

    assertThat(idsCalibre(pagina)).as("El filtro debe ignorar mayúsculas y acentos")
        .containsExactly(2);
  }

  @Test
  void paginaLibrosCalibre_ordenPorBibliotecaDescendente_muestraPrimeroLosDeLaBiblioteca() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_BIBLIOTECA, true, null, false));

    assertThat(idsCalibre(pagina).get(0)).as("El libro presente en la biblioteca debe ir primero")
        .isEqualTo(1);
  }

  @Test
  void paginaLibrosCalibre_segundaPagina_devuelveLosLibrosRestantes() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(
        new BusquedaLibroCalibre(2, 2, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, false, false, false, false, false));

    assertThat(idsCalibre(pagina)).as("La segunda página contiene el último libro")
        .containsExactly(1);
    assertThat(pagina.getTotal()).as("El total no depende de la paginación")
        .isEqualTo(3);
  }

  @Test
  void paginaLibrosCalibre_sinIntegracion_devuelvePaginaVacia() {
    cargaBiblioteca();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, false));

    assertThat(pagina.getResults()).as("Sin libros de Calibre no hay resultados")
        .isEmpty();
  }

  @Test
  void paginaLibrosCalibre_soloAutoresFavoritos_usaAutoresFavoritosDePreferencias() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Neil Gaiman"));
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(
        new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, false, true, false, false, false));

    assertThat(idsCalibre(pagina)).as("Solo deben quedar los libros de autores favoritos")
        .containsExactly(1);
  }

  @Test
  void paginaLibrosCalibre_libroConDatosPropios_anadeDatosPropios() {
    DatosLibro datos = new DatosLibro(4, "Muy bueno");
    when(datosLibroService.obtener(anyCollection())).thenReturn(Map.of(UUID_GOOD_OMENS, datos));
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, false));

    assertThat(pagina.getResults()).extracting(LibroCalibre::getIdCalibre, LibroCalibre::getDatosPropios)
        .as("Solo el libro con datos guardados los tiene")
        .containsExactly(tuple(2, null), tuple(3, null), tuple(1, datos));
  }

  @Test
  void guardaDatosLibroCalibre_libroConUnIdEpl_guardaConEseIdEpl() {
    DatosLibro datos = new DatosLibro(5, null);
    when(datosLibroService.guardar(UUID_GOOD_OMENS, 3, datos)).thenReturn(datos);
    cargaBibliotecaConLibrosCalibre();

    DatosLibro guardados = bibliotecaService.guardaDatosLibroCalibre(UUID_GOOD_OMENS, datos);

    assertThat(guardados).as("Se devuelven los datos guardados")
        .isSameAs(datos);
    verify(datosLibroService).guardar(UUID_GOOD_OMENS, 3, datos);
  }

  @Test
  void guardaDatosLibroCalibre_uuidDesconocido_lanzaExcepcion() {
    cargaBibliotecaConLibrosCalibre();
    DatosLibro datos = new DatosLibro(5, null);

    assertThatThrownBy(() -> bibliotecaService.guardaDatosLibroCalibre("99999999-9999-9999-9999-999999999999", datos))
        .as("Un uuid que no está en Calibre no se puede guardar")
        .isInstanceOf(NoSuchElementException.class);
  }

  @Test
  void paginaLibrosCalibre_ordenPorPuntuacion_ordenaConLosDatosDeTodosLosLibros() {
    DatosLibro datos = new DatosLibro(4, null);
    when(datosLibroService.obtenerTodos()).thenReturn(Map.of(UUID_GOOD_OMENS, datos));
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_PUNTUACION, true, null, false));

    assertThat(pagina.getResults()).extracting(LibroCalibre::getIdCalibre, LibroCalibre::getDatosPropios)
        .as("El libro puntuado va primero y conserva sus datos")
        .containsExactly(tuple(1, datos), tuple(3, null), tuple(2, null));
    verify(datosLibroService, never()).obtener(anyCollection());
  }

  @Test
  void paginaLibrosCalibre_ordenPorTitulo_soloLeeDatosDeLaPagina() {
    cargaBibliotecaConLibrosCalibre();

    bibliotecaService.paginaLibrosCalibre(busquedaCalibre(LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, false));

    verify(datosLibroService, never()).obtenerTodos();
    verify(datosLibroService).obtener(anyCollection());
  }

  @Test
  void paginaLibrosCalibre_soloPuntuados_devuelveSoloLosLibrosPuntuados() {
    DatosLibro datos = new DatosLibro(4, null);
    when(datosLibroService.obtenerTodos()).thenReturn(Map.of(UUID_GOOD_OMENS, datos));
    cargaBibliotecaConLibrosCalibre();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(
        new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, false, false, false, false, true));

    assertThat(pagina.getResults()).extracting(LibroCalibre::getIdCalibre, LibroCalibre::getDatosPropios)
        .as("Solo el libro puntuado, con sus datos")
        .containsExactly(tuple(1, datos));
    assertThat(pagina.getTotal()).as("El total cuenta solo los puntuados")
        .isEqualTo(1);
  }

  @Test
  void update_conLibrosCalibre_incluyeLosAutoresDeCalibre() {
    cargaBibliotecaConLibrosCalibre();

    assertThat(bibliotecaService.getAutores()).as("Los autores de EPL cuentan sus libros de Calibre y se añaden los que solo están en Calibre")
        .extracting(Autor::getNombre, Autor::getLibros, Autor::getLibrosCalibre)
        .containsExactlyInAnyOrder(tuple("Patrick Rothfuss", 2, 0), tuple("Terry Pratchett", 1, 1), tuple("Neil Gaiman", 1, 1),
            tuple("Mercè Rodoreda", 1, 0), tuple("Autora Desconocida", 0, 1), tuple("Otro Autor", 0, 1));
    assertThat(bibliotecaService.getSumario()
        .getAutores()).as("El sumario solo cuenta los autores con libros en la biblioteca")
        .isEqualTo(4);
  }

  @Test
  void update_autorCalibreConNombreParecido_noLoDuplica() {
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(1, "Otro", "Mercè Rodoreda", "Catalán", List.of()),
        new LibroCalibre(2, "Más", "Merce Rodoreda & Mercè Rodoreda", "Catalán", List.of())));
    cargaBiblioteca();

    assertThat(bibliotecaService.getAutores()).as("El autor de Calibre se cuenta en el de EPL, una vez por libro")
        .filteredOn(autor -> autor.getNombre()
            .startsWith("Merc"))
        .extracting(Autor::getNombre, Autor::getLibros, Autor::getLibrosCalibre)
        .containsExactly(tuple("Mercè Rodoreda", 1, 2));
  }

  @Test
  void update_autorCalibreConEspaciosRepetidos_loCuentaEnElDeEpl() {
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(1, "Otro", "Mercè  Rodoreda", "Catalán", List.of()),
        new LibroCalibre(2, "Nuevo", " Autora   Nueva ", "Español", List.of())));
    cargaBiblioteca();

    assertThat(bibliotecaService.getAutores()).as("Los espacios repetidos no impiden reconocer al autor ni se muestran")
        .filteredOn(Autor::tieneLibros, false)
        .extracting(Autor::getNombre, Autor::getLibrosCalibre)
        .containsExactly(tuple("Autora Nueva", 1));
    assertThat(bibliotecaService.getAutores()).filteredOn(autor -> autor.getNombre()
        .startsWith("Merc"))
        .extracting(Autor::getNombre, Autor::getLibros, Autor::getLibrosCalibre)
        .containsExactly(tuple("Mercè Rodoreda", 1, 1));
  }

  @Test
  void update_autorSoloEnCalibreFavorito_loMarcaComoFavorito() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Autora Desconocida"));
    cargaBibliotecaConLibrosCalibre();

    Pagina<Autor> pagina = bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, true, null));

    assertThat(pagina.getResults()).as("Un autor que solo está en Calibre también puede ser favorito")
        .extracting(Autor::getNombre)
        .containsExactly("Autora Desconocida");
  }

  @Test
  void updateCalibre_nuevosLibrosCalibre_actualizaLosAutores() {
    cargaBiblioteca();
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(7, "Nuevo", "Autor Nuevo", "Español", List.of())));

    bibliotecaService.updateCalibre(true);

    assertThat(bibliotecaService.getAutores()).as("Al recargar Calibre aparecen sus autores nuevos")
        .extracting(Autor::getNombre)
        .contains("Autor Nuevo");
  }

  @Test
  void paginaAutor_porLibrosCalibre_ordenaPorLibrosEnCalibre() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<Autor> pagina = bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 3, AUTOR_ORDERING.POR_LIBROS_CALIBRE, true, false, null));

    assertThat(pagina.getResults()).as("Primero los que tienen más libros en Calibre, por nombre")
        .extracting(Autor::getNombre)
        .containsExactly("Autora Desconocida", "Neil Gaiman", "Otro Autor");
  }

  @Test
  void update_conLibrosCalibre_cuentaLosLibrosDeCalibrePorIdioma() {
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(1, "Good Omens", "Terry Pratchett", "Inglés", List.of(3)),
        new LibroCalibre(2, "Uno", "Alguien", "español", List.of()), new LibroCalibre(3, "Dos", "Alguien", "Español", List.of()),
        new LibroCalibre(4, "Trois", "Quelqu'un", "Francés", List.of()), new LibroCalibre(5, "Sin idioma", "Alguien", null, List.of())));
    cargaBiblioteca();

    assertThat(bibliotecaService.getIdiomas()).as("Los idiomas de EPL cuentan sus libros de Calibre y se añaden los que solo están en Calibre")
        .extracting(Idioma::getNombre, Idioma::getLibros, Idioma::getLibrosCalibre)
        .containsExactlyInAnyOrder(tuple("Español", 2, 2), tuple("Inglés", 1, 1), tuple("Catalán", 1, 0), tuple("Francés", 0, 1));
    assertThat(bibliotecaService.getSumario()
        .getIdiomas()).as("El sumario solo cuenta los idiomas con libros en la biblioteca")
        .isEqualTo(3);
  }

  @Test
  void update_idiomaSoloEnCalibreFavorito_loMarcaComoFavorito() {
    when(preferencesService.getIdiomasPreferidos()).thenReturn(Set.of("Francés"));
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(4, "Trois", "Quelqu'un", "Francés", List.of())));
    cargaBiblioteca();

    Pagina<Idioma> pagina = bibliotecaService.paginaIdioma(new BusquedaElemento<>(1, 10, IDIOMA_ORDERING.POR_IDIOMA, false, true, null));

    assertThat(pagina.getResults()).as("Un idioma que solo está en Calibre también puede ser favorito")
        .extracting(Idioma::getNombre)
        .containsExactly("Francés");
  }

  @Test
  void paginaIdioma_porLibrosCalibre_ordenaPorLibrosEnCalibre() {
    cargaBibliotecaConLibrosCalibre();

    Pagina<Idioma> pagina = bibliotecaService.paginaIdioma(new BusquedaElemento<>(1, 2, IDIOMA_ORDERING.POR_LIBROS_CALIBRE, true, false, null));

    assertThat(pagina.getResults()).as("Primero el que tiene más libros en Calibre")
        .extracting(Idioma::getNombre, Idioma::getLibrosCalibre)
        .containsExactly(tuple("Español", 2), tuple("Inglés", 1));
  }

  @Test
  void update_conLibrosCalibre_cuentaLosLibrosDeCalibrePorGenero() {
    when(calibreService.updateLibros(any()))
        .thenReturn(List.of(new LibroCalibre(1, "Good Omens", "Terry Pratchett", "Inglés", List.of(3)).withGeneros("Humor, Fantasía"),
            new LibroCalibre(2, "Otro", "Alguien", "Español", List.of()).withGeneros("fantasia,Fantasía,Terror"),
            new LibroCalibre(3, "Sin etiquetas", "Alguien", "Español", List.of())));
    cargaBiblioteca();

    assertThat(bibliotecaService.getGeneros()).as("Las etiquetas de Calibre cuentan en el género de EPL y se añaden las que solo están en Calibre")
        .extracting(Genero::getNombre, Genero::getLibros, Genero::getLibrosCalibre)
        .containsExactlyInAnyOrder(tuple("Fantasía", 2, 2), tuple("Novela", 2, 0), tuple("Humor", 1, 1), tuple("Terror", 0, 1));
    assertThat(bibliotecaService.getSumario()
        .getGeneros()).as("El sumario solo cuenta los géneros con libros en la biblioteca")
        .isEqualTo(3);
  }

  @Test
  void paginaLibrosCalibre_soloGenerosFavoritos_devuelveLosLibrosConAlgunGeneroFavorito() {
    when(preferencesService.getGenerosPreferidos()).thenReturn(Set.of("Terror"));
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(1, "Miedo", "Alguien", "Español", List.of()).withGeneros("Terror"),
        new LibroCalibre(2, "Risa", "Alguien", "Español", List.of()).withGeneros("Humor")));
    cargaBiblioteca();

    Pagina<LibroCalibre> pagina = bibliotecaService.paginaLibrosCalibre(
        new BusquedaLibroCalibre(1, 10, LIBRO_CALIBRE_ORDERING.POR_TITULO, false, null, null, null, null, null, false, false, false, true, false));

    assertThat(pagina.getResults()).extracting(LibroCalibre::getIdCalibre)
        .as("Solo los libros con algún género favorito")
        .containsExactly(1);
  }

  @Test
  void paginaGenero_porLibrosCalibre_ordenaPorLibrosEnCalibre() {
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(1, "A", "Alguien", "Español", List.of()).withGeneros("Terror"),
        new LibroCalibre(2, "B", "Alguien", "Español", List.of()).withGeneros("Terror,Humor")));
    cargaBiblioteca();

    Pagina<Genero> pagina = bibliotecaService.paginaGenero(new BusquedaElemento<>(1, 2, GENERO_ORDERING.POR_LIBROS_CALIBRE, true, false, null));

    assertThat(pagina.getResults()).extracting(Genero::getNombre, Genero::getLibrosCalibre)
        .as("Primero el que tiene más libros en Calibre")
        .containsExactly(tuple("Terror", 2), tuple("Humor", 1));
  }

  private void asignaPaisesDePrueba() {
    bibliotecaService.asignaPaisesAutores(Map.of("Patrick Rothfuss", "Estados Unidos", "Terry Pratchett", "Reino Unido", "Neil Gaiman",
        "Reino Unido, Estados Unidos", "Mercè Rodoreda", "España"));
  }

  private Pagina<Autor> paginaAutoresPorPais(String filtroPais,
      boolean reversed) {
    return bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_PAIS, reversed, false, null, Autor.AUTOR_PAIS, filtroPais));
  }

  @Test
  void updateCalibre_autoresRecopilados_publicaEventoDeAutoresRecopilados() {
    cargaBiblioteca();

    verify(publicadorEventos).publishEvent(any(AutoresRecopiladosEvent.class));
  }

  @Test
  void asignaPaisesAutores_paisesConocidos_asignaPaisYCuentaAutoresConPaisEnSumario() {
    cargaBiblioteca();

    bibliotecaService.asignaPaisesAutores(Map.of("Patrick Rothfuss", "Estados Unidos", "Autor inexistente", "Francia"));

    assertThat(bibliotecaService.getAutores()).as("Solo cambia el autor con país")
        .extracting(Autor::getNombre, Autor::getPais)
        .contains(tuple("Patrick Rothfuss", "Estados Unidos"), tuple("Mercè Rodoreda", null));
    assertThat(bibliotecaService.getSumario()
        .getAutoresConPais()).as("Autores con país en el sumario")
        .isEqualTo(1);
  }

  @Test
  void asignaPaisesAutores_paisNulo_quitaElPais() {
    cargaBiblioteca();
    asignaPaisesDePrueba();
    Map<String, String> sinPais = new java.util.HashMap<>();
    sinPais.put("Mercè Rodoreda", null);

    bibliotecaService.asignaPaisesAutores(sinPais);

    assertThat(bibliotecaService.getAutores()).as("El país nulo lo quita")
        .filteredOn(autor -> "Mercè Rodoreda".equals(autor.getNombre()))
        .extracting(Autor::getPais)
        .containsOnlyNulls();
  }

  @Test
  void paginaAutor_filtroPaisSinAcentos_devuelveAutoresDeEsePais() {
    cargaBiblioteca();
    asignaPaisesDePrueba();

    Pagina<Autor> pagina = paginaAutoresPorPais("espana", false);

    assertThat(pagina.getResults()).as("El filtro de país ignora acentos y mayúsculas")
        .extracting(Autor::getNombre)
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void paginaAutor_filtroPaisConVariosPaises_encuentraCualquieraDeEllos() {
    cargaBiblioteca();
    asignaPaisesDePrueba();

    Pagina<Autor> pagina = paginaAutoresPorPais("Estados Unidos", false);

    assertThat(pagina.getResults()).as("Un autor con varios países aparece en cada uno")
        .extracting(Autor::getNombre)
        .containsExactlyInAnyOrder("Patrick Rothfuss", "Neil Gaiman");
  }

  @Test
  void paginaAutor_ordenPorPaisDescendente_ordenaPorPaisYNombre() {
    cargaBiblioteca();
    asignaPaisesDePrueba();

    Pagina<Autor> pagina = paginaAutoresPorPais(null, true);

    assertThat(pagina.getResults()).as("Orden descendente por el texto del país: «reino unido, estados unidos» va antes que «reino unido»")
        .extracting(Autor::getNombre)
        .containsExactly("Neil Gaiman", "Terry Pratchett", "Patrick Rothfuss", "Mercè Rodoreda");
  }

  @Test
  void getPaises_catalogo_cuentaCadaLibroUnaVezPorPais() {
    cargaBiblioteca();
    asignaPaisesDePrueba();

    Pagina<Pais> paises = bibliotecaService.getPaises(10, false);

    assertThat(paises.getResults()).as("Good Omens cuenta una vez en Reino Unido aunque tenga dos autores británicos")
        .containsExactly(new Pais("Estados Unidos", 3), new Pais("España", 1), new Pais("Reino Unido", 1));
  }

  @Test
  void getPaises_soloEnCalibre_cuentaSoloLosLibrosDeCalibre() {
    cargaBibliotecaConCalibre(Set.of(3));
    asignaPaisesDePrueba();

    Pagina<Pais> paises = bibliotecaService.getPaises(10, true);

    assertThat(paises.getResults()).as("Solo cuenta Good Omens, que está en Calibre")
        .containsExactly(new Pais("Estados Unidos", 1), new Pais("Reino Unido", 1));
  }

  @Test
  void getPaises_limite_devuelveLosPaisesConMasLibros() {
    cargaBiblioteca();
    asignaPaisesDePrueba();

    assertThat(bibliotecaService.getPaises(1, false)
        .getResults()).as("Solo el país con más libros")
        .containsExactly(new Pais("Estados Unidos", 3));
  }

  @Test
  void nombresAutoresPorPrioridad_autoresDeCalibreYFavoritos_vanPrimero() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Mercè Rodoreda"));
    when(calibreService.updateLibros(any())).thenReturn(List.of(new LibroCalibre(9, "Libro de Calibre", "Autora de Calibre", "Español", List.of()),
        new LibroCalibre(10, "Anónimo", "AA. VV.", "Español", List.of())));
    cargaBiblioteca();

    assertThat(bibliotecaService.nombresAutoresPorPrioridad()).as("Primero Calibre y favoritos, después por libros, sin AA. VV.")
        .containsExactly("Mercè Rodoreda", "Autora de Calibre", "Patrick Rothfuss", "Neil Gaiman", "Terry Pratchett");
  }

  @Test
  void existeAutor_nombreExactoODesconocido_indicaSiExiste() {
    cargaBiblioteca();

    assertThat(bibliotecaService.existeAutor("Mercè Rodoreda")).as("Autor de la biblioteca")
        .isTrue();
    assertThat(bibliotecaService.existeAutor("merce rodoreda")).as("El nombre ha de ser exacto")
        .isFalse();
  }

  @Test
  void getContinentes_catalogo_cuentaCadaLibroUnaVezPorContinente() {
    cargaBiblioteca();
    asignaPaisesDePrueba();
    bibliotecaService.asignaContinentesPaises(
        Map.of("Estados Unidos", List.of("América del Norte"), "Reino Unido", List.of("Europa"), "España", List.of("Europa")));

    Pagina<Pais> continentes = bibliotecaService.getContinentes(10, false);

    assertThat(continentes.getResults()).as("Good Omens cuenta una vez en cada continente de sus autores")
        .containsExactly(new Pais("América del Norte", 3), new Pais("Europa", 2));
  }

  @Test
  void getContinentes_paisSinContinente_noCuentaSusLibros() {
    cargaBiblioteca();
    asignaPaisesDePrueba();
    bibliotecaService.asignaContinentesPaises(Map.of("España", List.of("Europa")));

    assertThat(bibliotecaService.getContinentes(10, false)
        .getResults()).as("Solo cuentan los países con continente conocido")
        .containsExactly(new Pais("Europa", 1));
  }

  @Test
  void getContinentes_soloEnCalibre_cuentaSoloLosLibrosDeCalibre() {
    cargaBibliotecaConCalibre(Set.of(3));
    asignaPaisesDePrueba();
    bibliotecaService.asignaContinentesPaises(Map.of("Estados Unidos", List.of("América del Norte"), "Reino Unido", List.of("Europa")));

    assertThat(bibliotecaService.getContinentes(10, true)
        .getResults()).as("Solo cuenta Good Omens, que está en Calibre")
        .containsExactly(new Pais("América del Norte", 1), new Pais("Europa", 1));
  }
}
