package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.Genero;
import org.greeneyed.epl.librarian.model.Idioma;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.Pagina;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Tests unitaris de {@link BibliotecaService} amb una biblioteca petita en
 * memòria.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BibliotecaServiceTest {

  private static final LocalDateTime DATA_ACTUALITZACIO = LocalDateTime.of(2024, 1, 15, 10, 30);

  @Mock
  private PreferencesService preferencesService;

  @Mock
  private CalibreService calibreService;

  @Mock
  private VersionService versionService;

  private BibliotecaService bibliotecaService;

  @BeforeEach
  void setUp() {
    bibliotecaService = new BibliotecaService(Mappers.getMapper(MapperService.class), preferencesService, calibreService, versionService);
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

  private static List<LibroCSV> llibresDeProva() {
    return List.of(creaLibroCSV(1, "El nombre del viento", "Patrick Rothfuss", "Fantasía,Novela", "Español"),
        creaLibroCSV(2, "El temor de un hombre sabio", "Patrick Rothfuss", "Fantasía", "Español"),
        creaLibroCSV(3, "Good Omens", "Terry Pratchett & Neil Gaiman", "Humor", "Inglés"),
        creaLibroCSV(4, "Mirall trencat", "Mercè Rodoreda", "Novela", "Catalán"));
  }

  private void carregaBiblioteca() {
    bibliotecaService.update(new UpdateSpec(DATA_ACTUALITZACIO, llibresDeProva(), true));
  }

  private void carregaBibliotecaAmbCalibre(Set<Integer> idsEnCalibre) {
    when(calibreService.updateLibros(any())).thenReturn(idsEnCalibre);
    carregaBiblioteca();
  }

  private BusquedaLibro busqueda(int numeroPagina,
      int porPagina,
      boolean reversed,
      String filtroTitulo,
      String filtroAutor) {
    return new BusquedaLibro(bibliotecaService, numeroPagina, porPagina, BOOK_ORDERING.POR_TITULO, reversed, filtroTitulo, null, filtroAutor, null,
        null, null, false, false, false, null, null);
  }

  private BusquedaLibro busquedaAmbFlags(boolean soloAutoresFavoritos,
      Boolean soloNoEnPropiedad,
      Boolean ocultarDescartados) {
    return new BusquedaLibro(bibliotecaService, 1, 10, BOOK_ORDERING.POR_TITULO, false, null, null, null, null, null, null, soloAutoresFavoritos,
        false, false, soloNoEnPropiedad, ocultarDescartados);
  }

  private BusquedaLibro busquedaPerGenere(String filtroGenero) {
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
  void update_llibresValids_carregaLlibresAutorsGeneresIIdiomes() {
    carregaBiblioteca();

    assertThat(bibliotecaService.getLibreria()).as("S'haurien de carregar tots els llibres")
        .hasSize(4);
    assertThat(bibliotecaService.getAutores()).as("Els autors s'han de separar i deduplicar")
        .extracting(Autor::getNombre, Autor::getLibros)
        .containsExactlyInAnyOrder(tuple("Patrick Rothfuss", 2), tuple("Terry Pratchett", 1), tuple("Neil Gaiman", 1), tuple("Mercè Rodoreda", 1));
    assertThat(bibliotecaService.getGeneros()).as("Els gèneres s'han de separar i comptar")
        .extracting(Genero::getNombre, Genero::getLibros)
        .containsExactlyInAnyOrder(tuple("Fantasía", 2), tuple("Novela", 2), tuple("Humor", 1));
    assertThat(bibliotecaService.getIdiomas()).as("Els idiomes s'han de comptar")
        .extracting(Idioma::getNombre, Idioma::getLibros)
        .containsExactlyInAnyOrder(tuple("Español", 2), tuple("Inglés", 1), tuple("Catalán", 1));
  }

  @Test
  void update_ambPreferencies_marcaFavoritsIDescartats() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss"));
    when(preferencesService.getGenerosPreferidos()).thenReturn(Set.of("Humor"));
    when(preferencesService.getIdiomasPreferidos()).thenReturn(Set.of("Catalán"));
    when(preferencesService.getDescartadosOcultos()).thenReturn(Set.of(3));

    carregaBiblioteca();

    assertThat(bibliotecaService.getAutores()).as("Només l'autor preferit ha de ser favorit")
        .filteredOn(Autor::getFavorito)
        .extracting(Autor::getNombre)
        .containsExactly("Patrick Rothfuss");
    assertThat(bibliotecaService.getGeneros()).as("Només el gènere preferit ha de ser favorit")
        .filteredOn(Genero::getFavorito)
        .extracting(Genero::getNombre)
        .containsExactly("Humor");
    assertThat(bibliotecaService.getIdiomas()).as("Només l'idioma preferit ha de ser favorit")
        .filteredOn(Idioma::getFavorito)
        .extracting(Idioma::getNombre)
        .containsExactly("Catalán");
    assertThat(bibliotecaService.getLibreria()).as("Només el llibre descartat ha d'estar descartat")
        .filteredOn(Libro::getDescartado)
        .extracting(Libro::getId)
        .containsExactly(3);
  }

  @Test
  void paginaLibros_senseFiltres_retornaPrimeraPaginaOrdenadaPerTitol() {
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 3, false, null, null));

    assertThat(pagina.getTotal()).as("El total ha d'incloure tots els llibres")
        .isEqualTo(4);
    assertThat(ids(pagina)).as("La primera pàgina ha de contenir els tres primers títols")
        .containsExactly(1, 2, 3);
  }

  @Test
  void paginaLibros_segonaPagina_retornaLlibresRestants() {
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(2, 3, false, null, null));

    assertThat(pagina.getTotal()).as("El total no depèn de la pàgina")
        .isEqualTo(4);
    assertThat(ids(pagina)).as("La segona pàgina ha de contenir el llibre restant")
        .containsExactly(4);
  }

  @Test
  void paginaLibros_ordreInvers_retornaTitolsDescendents() {
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 10, true, null, null));

    assertThat(ids(pagina)).as("L'ordre invers ha de retornar els títols de manera descendent")
        .containsExactly(4, 3, 2, 1);
  }

  @Test
  void paginaLibros_filtreTitolSenseAccents_retornaCoincidencies() {
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 10, false, "VIENTO", null));

    assertThat(ids(pagina)).as("El filtre de títol no ha de distingir majúscules")
        .containsExactly(1);
  }

  @Test
  void paginaLibros_filtreAutorAmbAccents_retornaCoincidencies() {
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busqueda(1, 10, false, null, "mercè"));

    assertThat(ids(pagina)).as("El filtre d'autor no ha de distingir accents")
        .containsExactly(4);
  }

  @Test
  void paginaLibros_qualsevolBusqueda_desaMarcatsALesPreferencies() {
    carregaBiblioteca();

    bibliotecaService.paginaLibros(busquedaAmbFlags(true, Boolean.TRUE, Boolean.FALSE));

    verify(preferencesService).actualizarAutoresPreferidosMarcado(true);
    verify(preferencesService).actualizarGenerosPreferidosMarcado(false);
    verify(preferencesService).actualizarIdiomasPreferidosMarcado(false);
    verify(preferencesService).actualizarDescartadosOcultosMarcado(Boolean.FALSE);
    verify(preferencesService).actualizarSoloNoEnPropiedadMarcado(Boolean.TRUE);
  }

  @Test
  void paginaLibros_ocultarDescartats_excloouLlibresDescartats() {
    carregaBiblioteca();
    bibliotecaService.setDescarte(1, true);

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaAmbFlags(false, null, Boolean.TRUE));

    assertThat(ids(pagina)).as("Els llibres descartats no s'han de mostrar")
        .containsExactly(2, 3, 4);
  }

  @Test
  void setDescarte_descartarIRecuperar_actualitzaEstatDelLlibre() {
    carregaBiblioteca();

    bibliotecaService.setDescarte(2, true);
    bibliotecaService.setDescarte(2, false);

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaAmbFlags(false, null, Boolean.TRUE));
    assertThat(ids(pagina)).as("Un llibre recuperat s'ha de tornar a mostrar")
        .containsExactly(1, 2, 3, 4);
  }

  @Test
  void paginaLibros_soloNoEnPropiedad_excloouLlibresDeCalibre() {
    carregaBibliotecaAmbCalibre(Set.of(1));

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaAmbFlags(false, Boolean.TRUE, null));

    assertThat(ids(pagina)).as("Els llibres de Calibre no s'han de mostrar")
        .containsExactly(2, 3, 4);
  }

  @Test
  void paginaLibros_soloAutoresFavoritos_retornaNomesLlibresDAutorsFavorits() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss"));
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(true);
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaAmbFlags(true, null, null));

    assertThat(ids(pagina)).as("Només s'han de mostrar llibres d'autors favorits")
        .containsExactly(1, 2);
  }

  @Test
  void paginaLibros_soloAutoresFavoritosSensePreferits_ignoraFiltre() {
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(false);
    carregaBiblioteca();

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaAmbFlags(true, null, null));

    assertThat(pagina.getTotal()).as("Sense autors preferits, el filtre no s'ha d'aplicar")
        .isEqualTo(4);
  }

  @Test
  void paginaAutor_filtreNom_retornaAutorsCoincidentsAmbFavorit() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Terry Pratchett"));
    carregaBiblioteca();

    Pagina<Autor> pagina = bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, false, "PRATCH"));

    assertThat(pagina.getTotal()).as("Només un autor coincideix amb el filtre")
        .isEqualTo(1);
    assertThat(pagina.getResults()
        .get(0)
        .getFavorito()).as("L'autor s'ha de marcar com a favorit segons les preferències")
        .isTrue();
  }

  @Test
  void paginaAutor_nomesFavorits_retornaNomesFavorits() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Mercè Rodoreda"));
    carregaBiblioteca();

    Pagina<Autor> pagina = bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, true, null));

    assertThat(pagina.getTotal()).as("Només hi ha un autor favorit")
        .isEqualTo(1);
    assertThat(pagina.getResults()).extracting(Autor::getNombre)
        .as("L'únic resultat ha de ser l'autor favorit")
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void actualizaAutoresPreferidos_favoritEliminat_desmarcaAutor() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss", "Mercè Rodoreda"));
    carregaBiblioteca();

    bibliotecaService.actualizaAutoresPreferidos(Set.of("Mercè Rodoreda"));

    assertThat(bibliotecaService.getAutores()).filteredOn(Autor::getFavorito)
        .extracting(Autor::getNombre)
        .as("Un autor eliminat de favorits s'ha de desmarcar")
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void actualizaIdiomasYGenerosFavoritos_favoritsEliminats_desmarcaElements() {
    when(preferencesService.getIdiomasPreferidos()).thenReturn(Set.of("Catalán"));
    when(preferencesService.getGenerosPreferidos()).thenReturn(Set.of("Humor"));
    carregaBiblioteca();

    bibliotecaService.actualizaIdiomasFavoritos(Set.of());
    bibliotecaService.actualizaGenerosFavoritos(Set.of("Novela"));

    assertThat(bibliotecaService.getIdiomas()).filteredOn(Idioma::getFavorito)
        .as("Cap idioma ha de quedar com a favorit")
        .isEmpty();
    assertThat(bibliotecaService.getGeneros()).filteredOn(Genero::getFavorito)
        .extracting(Genero::getNombre)
        .as("Només el nou gènere favorit ha d'estar marcat")
        .containsExactly("Novela");
  }

  @Test
  void paginaLibros_soloAutoresFavoritosDespresDEliminarFavorit_noRetornaLlibresDeLAutorEliminat() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Patrick Rothfuss"));
    when(preferencesService.canAplyAutoresFavoritos()).thenReturn(true);
    carregaBiblioteca();
    bibliotecaService.actualizaAutoresPreferidos(Set.of("Mercè Rodoreda"));

    Pagina<Libro> pagina = bibliotecaService.paginaLibros(busquedaAmbFlags(true, null, null));

    assertThat(ids(pagina)).as("L'índex de favorits ha de reflectir l'autor eliminat")
        .containsExactly(4);
  }

  @Test
  void paginaAutor_consulta_noModificaEstatDeFavorit() {
    when(preferencesService.getAutoresPreferidos()).thenReturn(Set.of("Mercè Rodoreda"));
    carregaBiblioteca();

    bibliotecaService.paginaAutor(new BusquedaElemento<>(1, 10, AUTOR_ORDERING.POR_AUTOR, false, false, null));

    assertThat(bibliotecaService.getAutores()).filteredOn(Autor::getFavorito)
        .extracting(Autor::getNombre)
        .as("Consultar autors no ha de canviar quins són favorits")
        .containsExactly("Mercè Rodoreda");
  }

  @Test
  void update_llibresSenseAutorNiIdioma_carregaBibliotecaSencera() {
    LibroCSV senseAutorNiIdioma = creaLibroCSV(5, "Anònim", null, null, null);
    List<LibroCSV> llibres = new ArrayList<>(llibresDeProva());
    llibres.add(senseAutorNiIdioma);

    bibliotecaService.update(new UpdateSpec(DATA_ACTUALITZACIO, llibres, true));

    assertThat(bibliotecaService.getLibreria()).as("Tots els llibres s'han de carregar")
        .hasSize(5);
    assertThat(bibliotecaService.getAutores()).as("Els llibres sense autor no han d'afegir autors")
        .hasSize(4);
    assertThat(bibliotecaService.getIdiomas()).as("Els llibres sense idioma no han d'afegir idiomes")
        .hasSize(3);
    assertThat(bibliotecaService.getGeneros()).as("Els llibres sense gènere no han d'afegir gèneres")
        .hasSize(3);
  }

  @Test
  void paginaGenero_ordenatPerLlibresDescendent_retornaMesPopularsPrimer() {
    carregaBiblioteca();

    Pagina<Genero> pagina = bibliotecaService.paginaGenero(new BusquedaElemento<>(1, 1, GENERO_ORDERING.POR_LIBROS, true, false, null));

    assertThat(pagina.getTotal()).as("El total ha d'incloure tots els gèneres")
        .isEqualTo(3);
    assertThat(pagina.getResults()
        .get(0)
        .getLibros()).as("El primer gènere ha de ser un dels que tenen més llibres")
        .isEqualTo(2);
  }

  @Test
  void paginaIdioma_ordenatPerNom_retornaIdiomesAlfabetics() {
    carregaBiblioteca();

    Pagina<Idioma> pagina = bibliotecaService.paginaIdioma(new BusquedaElemento<>(1, 10, IDIOMA_ORDERING.POR_IDIOMA, false, false, null));

    assertThat(pagina.getResults()).extracting(Idioma::getNombre)
        .as("Els idiomes s'han d'ordenar pel nom normalitzat")
        .containsExactly("Catalán", "Español", "Inglés");
  }

  @Test
  void getSumario_bibliotecaCarregada_retornaComptadorsIConfiguracio() {
    when(versionService.getLatestVersion()).thenReturn("9.9.9");
    when(calibreService.isEnabled()).thenReturn(true);
    when(preferencesService.eplReloadEnabled()).thenReturn(true);
    when(preferencesService.thumbnailsInMain()).thenReturn(false);
    carregaBiblioteca();

    Sumario sumario = bibliotecaService.getSumario();

    assertThat(sumario.getLibros()).as("Nombre de llibres")
        .isEqualTo(4);
    assertThat(sumario.getIdiomas()).as("Nombre d'idiomes")
        .isEqualTo(3);
    assertThat(sumario.getAutores()).as("El sumari ha de comptar els autors individuals, separant les coautories")
        .isEqualTo(4);
    assertThat(sumario.getGeneros()).as("Nombre de gèneres")
        .isEqualTo(3);
    assertThat(sumario.getLatestVersion()).as("Última versió publicada")
        .isEqualTo("9.9.9");
    assertThat(sumario.isIntegracionCalibreHabilitada()).as("Integració amb Calibre")
        .isTrue();
    assertThat(sumario.isRecargaEPLHabilitada()).as("Recàrrega d'EPL")
        .isTrue();
    assertThat(sumario.isMiniaturasEnTabla()).as("Miniatures a la taula")
        .isFalse();
  }

  @Test
  void paginaLibros_filtreGenereParcial_retornaLlibresAmbGenereCoincident() {
    carregaBiblioteca();

    assertThat(ids(bibliotecaService.paginaLibros(busquedaPerGenere("NOVEL")))).as("El filtre ha de trobar el gènere per subcadena")
        .containsExactly(1, 4);
  }

  @Test
  void paginaLibros_filtreGenereEntreDosGeneres_noRetornaResultats() {
    carregaBiblioteca();

    assertThat(ids(bibliotecaService.paginaLibros(busquedaPerGenere("ianov")))).as("El filtre no ha de coincidir a cavall de dos gèneres")
        .isEmpty();
  }

  @Test
  void getSumario_generesAmbEspais_comptaGeneresSenseDuplicats() {
    bibliotecaService.update(new UpdateSpec(DATA_ACTUALITZACIO,
        List.of(creaLibroCSV(1, "A", "Autor", "Fantasía, Novela", "Español"), creaLibroCSV(2, "B", "Autor", "Novela", "Español ")), true));

    Sumario sumario = bibliotecaService.getSumario();

    assertThat(sumario.getGeneros()).as("Els gèneres amb espais no s'han de comptar dues vegades")
        .isEqualTo(2);
    assertThat(sumario.getIdiomas()).as("Els idiomes amb espais no s'han de comptar dues vegades")
        .isEqualTo(1);
  }

  @Test
  void getSumario_versioDisponibleMesTard_recalculaSumari() {
    carregaBiblioteca();
    assertThat(bibliotecaService.getSumario()
        .getLatestVersion()).as("Abans de comprovar la versió no n'hi ha cap")
        .isNull();

    when(versionService.getLatestVersion()).thenReturn("2.0.0");

    assertThat(bibliotecaService.getSumario()
        .getLatestVersion()).as("Quan arriba la versió, el sumari s'ha d'actualitzar")
        .isEqualTo("2.0.0");
  }

  @Test
  void getSumario_cridesRepetides_retornaMateixaInstanciaFinsActualitzar() {
    carregaBiblioteca();

    Sumario primer = bibliotecaService.getSumario();

    assertThat(bibliotecaService.getSumario()).as("El sumari s'ha de reutilitzar mentre no hi hagi canvis")
        .isSameAs(primer);
    carregaBiblioteca();
    assertThat(bibliotecaService.getSumario()).as("Després d'actualitzar, el sumari s'ha de recalcular")
        .isNotSameAs(primer);
  }

  @Test
  void getTopAutores_llibresACalibre_retornaAutorsOrdenatsPerLlibres() {
    carregaBibliotecaAmbCalibre(Set.of(1, 2, 3));

    Pagina<Autor> top = bibliotecaService.getTopAutores(2);

    assertThat(top.getResults()).extracting(Autor::getNombre, Autor::getLibros)
        .as("S'han de retornar els autors amb més llibres a Calibre")
        .containsExactly(tuple("Patrick Rothfuss", 2), tuple("Terry Pratchett", 1));
    assertThat(top.getTotal()).as("El total coincideix amb els resultats retornats")
        .isEqualTo(2);
  }

  @Test
  void getTopAutores_autorIndeterminat_excloouAutorIndeterminat() {
    when(calibreService.updateLibros(any())).thenReturn(Set.of(10));
    bibliotecaService.update(new UpdateSpec(DATA_ACTUALITZACIO, List.of(creaLibroCSV(10, "Antologia", "AA. VV.", "Relatos", "Español")), true));

    assertThat(bibliotecaService.getTopAutores(10)
        .getResults()).as("L'autor 'AA. VV.' no ha d'aparèixer al rànquing")
        .isEmpty();
  }

  @Test
  void getTopIdiomas_llibresACalibre_excloouIdiomesSenseLlibres() {
    carregaBibliotecaAmbCalibre(Set.of(1, 2, 3));

    assertThat(bibliotecaService.getTopIdiomas(10)
        .getResults()).extracting(Idioma::getNombre, Idioma::getLibros)
        .as("Només s'han de retornar idiomes amb llibres a Calibre")
        .containsExactly(tuple("Español", 2), tuple("Inglés", 1));
  }

  @Test
  void getTopGeneros_llibresACalibre_retornaGeneresOrdenats() {
    carregaBibliotecaAmbCalibre(Set.of(1, 2, 3));

    assertThat(bibliotecaService.getTopGeneros(10)
        .getResults()).extracting(Genero::getNombre, Genero::getLibros)
        .as("Els gèneres s'ordenen per llibres i nom de manera descendent")
        .containsExactly(tuple("Fantasía", 2), tuple("Novela", 1), tuple("Humor", 1));
  }

  @Test
  void updateCalibre_llibreJaNoEsACalibre_desmarcaLlibre() {
    carregaBibliotecaAmbCalibre(Set.of(1));
    when(calibreService.updateLibros(any())).thenReturn(Set.of(2));

    bibliotecaService.updateCalibre(true);

    assertThat(bibliotecaService.getLibreria()).filteredOn(Libro::getInCalibre)
        .extracting(Libro::getId)
        .as("Només el llibre present ara a Calibre ha d'estar marcat")
        .containsExactly(2);
  }

  @Test
  void updateCalibre_cercaPerTitolIAutors_trobaLlibreIgnorantPuntuacioIOrdre() {
    carregaBiblioteca();
    AtomicReference<List<Integer>> trobats = new AtomicReference<>();
    when(calibreService.updateLibros(any())).thenAnswer(invocation -> {
      TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> cerca = invocation.getArgument(0);
      trobats.set(cerca.apply("Good-Omens.", "Neil Gaiman & Terry Pratchett", CALIBRE_LANGUAGE.eng));
      return new HashSet<>(trobats.get());
    });

    bibliotecaService.updateCalibre(false);

    assertThat(trobats.get()).as("La cerca ha d'ignorar puntuació del títol i ordre dels autors")
        .containsExactly(3);
  }

  @Test
  void updateCalibre_idiomaDiferent_noTrobaLlibre() {
    carregaBiblioteca();
    AtomicReference<List<Integer>> trobats = new AtomicReference<>(List.of(-1));
    when(calibreService.updateLibros(any())).thenAnswer(invocation -> {
      TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> cerca = invocation.getArgument(0);
      trobats.set(cerca.apply("Good Omens", "Terry Pratchett & Neil Gaiman", CALIBRE_LANGUAGE.spa));
      return new HashSet<Integer>();
    });

    bibliotecaService.updateCalibre(false);

    assertThat(trobats.get()).as("Si l'idioma no coincideix, la cerca no ha de trobar res")
        .isNull();
  }
}
