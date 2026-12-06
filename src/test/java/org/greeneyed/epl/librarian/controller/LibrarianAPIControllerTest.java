package org.greeneyed.epl.librarian.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;

import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.Pagina;
import org.greeneyed.epl.librarian.model.Sumario;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.BibliotecaService.AUTOR_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.BOOK_ORDERING;
import org.greeneyed.epl.librarian.services.DataLoaderService;
import org.greeneyed.epl.librarian.services.model.BusquedaElemento;
import org.greeneyed.epl.librarian.services.model.BusquedaLibro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tests unitaris de {@link LibrarianAPIController}.
 */
@ExtendWith(MockitoExtension.class)
class LibrarianAPIControllerTest {

  @Mock
  private BibliotecaService bibliotecaService;

  @Mock
  private DataLoaderService dataLoaderService;

  @Mock
  private ApplicationContext applicationContext;

  private LibrarianAPIController controller;

  @BeforeEach
  void setUp() {
    controller = new LibrarianAPIController(bibliotecaService, dataLoaderService, applicationContext);
  }

  @Test
  void sumario_bibliotecaCarregada_retornaSumariDelServei() {
    Sumario sumario = Sumario.builder()
        .libros(3)
        .build();
    when(bibliotecaService.getSumario()).thenReturn(sumario);

    ResponseEntity<Sumario> resposta = controller.sumario();

    assertThat(resposta.getStatusCode()).as("Codi de resposta")
        .isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).as("El sumari ha de venir del servei")
        .isSameAs(sumario);
  }

  @Test
  void updateCalibre_qualsevolCrida_actualitzaAmbReinici() {
    ResponseEntity<String> resposta = controller.updateCalibre();

    verify(bibliotecaService).updateCalibre(true);
    assertThat(resposta.getBody()).as("Cos de la resposta")
        .isEqualTo("OK");
  }

  @Test
  void updateData_dadesNoves_retornaOk() throws IOException {
    when(dataLoaderService.loadData()).thenReturn(true);

    ResponseEntity<String> resposta = controller.updateData();

    assertThat(resposta.getStatusCode()).as("Amb dades noves la resposta és OK")
        .isEqualTo(HttpStatus.OK);
  }

  @Test
  void updateData_senseDadesNoves_retornaNotModified() throws IOException {
    when(dataLoaderService.loadData()).thenReturn(false);

    ResponseEntity<String> resposta = controller.updateData();

    assertThat(resposta.getStatusCode()).as("Sense dades noves la resposta és 304")
        .isEqualTo(HttpStatus.NOT_MODIFIED);
  }

  @Test
  void updateData_errorDeLectura_retornaErrorIntern() throws IOException {
    when(dataLoaderService.loadData()).thenThrow(new IOException("Sense dades"));

    ResponseEntity<String> resposta = controller.updateData();

    assertThat(resposta.getStatusCode()).as("Un error de càrrega ha de retornar 500")
        .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(resposta.getBody()).as("El cos ha de contenir el missatge de l'error")
        .isEqualTo("Sense dades");
  }

  @Test
  void paginaLibro_ambFiltreData_construeixBusquedaAmbDataLocal() {
    Pagina<Libro> pagina = new Pagina<>();
    ArgumentCaptor<BusquedaLibro> captor = ArgumentCaptor.forClass(BusquedaLibro.class);
    when(bibliotecaService.paginaLibros(captor.capture())).thenReturn(pagina);
    LocalDate data = LocalDate.of(2022, 6, 30);
    long dataMillis = data.atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli();

    ResponseEntity<Pagina<Libro>> resposta = controller.paginaLibro(2, 20, true, BOOK_ORDERING.POR_AUTOR, "titol", "colleccio", "autor", "idioma",
        "genere", true, false, true, Boolean.TRUE, Boolean.FALSE, dataMillis);

    assertThat(resposta.getBody()).as("La pàgina ha de venir del servei")
        .isSameAs(pagina);
    BusquedaLibro busqueda = captor.getValue();
    assertThat(busqueda.getFiltroFecha()).as("La data en mil·lisegons s'ha de convertir a data local")
        .isEqualTo(data);
    assertThat(busqueda.getNumeroPagina()).as("Número de pàgina")
        .isEqualTo(2);
    assertThat(busqueda.getPorPagina()).as("Elements per pàgina")
        .isEqualTo(20);
    assertThat(busqueda.isReversed()).as("Ordre invers")
        .isTrue();
    assertThat(busqueda.getOrdering()).as("Ordenació")
        .isEqualTo(BOOK_ORDERING.POR_AUTOR);
    assertThat(busqueda.getFiltroTitulo()).as("Filtre de títol")
        .isEqualTo("titol");
    assertThat(busqueda.getFiltroColeccion()).as("Filtre de col·lecció")
        .isEqualTo("colleccio");
    assertThat(busqueda.getFiltroAutor()).as("Filtre d'autor")
        .isEqualTo("autor");
    assertThat(busqueda.getFiltroIdioma()).as("Filtre d'idioma")
        .isEqualTo("idioma");
    assertThat(busqueda.getFiltroGenero()).as("Filtre de gènere")
        .isEqualTo("genere");
    assertThat(busqueda.isSoloAutoresFavoritos()).as("Només autors favorits")
        .isTrue();
    assertThat(busqueda.isSoloIdiomasFavoritos()).as("Només idiomes favorits")
        .isFalse();
    assertThat(busqueda.isSoloGenerosFavoritos()).as("Només gèneres favorits")
        .isTrue();
    assertThat(busqueda.getSoloNoEnPropiedad()).as("Només no en propietat")
        .isTrue();
    assertThat(busqueda.getOcultarDescartados()).as("Ocultar descartats")
        .isFalse();
  }

  @Test
  void paginaLibro_senseFiltreData_construeixBusquedaSenseData() {
    ArgumentCaptor<BusquedaLibro> captor = ArgumentCaptor.forClass(BusquedaLibro.class);
    when(bibliotecaService.paginaLibros(captor.capture())).thenReturn(new Pagina<>());

    controller.paginaLibro(1, 10, false, BOOK_ORDERING.POR_TITULO, null, null, null, null, null, false, false, false, null, null, null);

    assertThat(captor.getValue()
        .getFiltroFecha()).as("Sense filtre de data, la data ha de ser nul·la")
        .isNull();
  }

  @Test
  void paginaAutores_parametresDeCerca_construeixBusquedaElement() {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<BusquedaElemento<Autor>> captor = ArgumentCaptor.forClass(BusquedaElemento.class);
    when(bibliotecaService.paginaAutor(captor.capture())).thenReturn(new Pagina<>());

    controller.paginaAutores(3, 15, true, AUTOR_ORDERING.POR_LIBROS, true, "rodoreda");

    BusquedaElemento<Autor> busqueda = captor.getValue();
    assertThat(busqueda.getNumeroPagina()).as("Número de pàgina")
        .isEqualTo(3);
    assertThat(busqueda.getPorPagina()).as("Elements per pàgina")
        .isEqualTo(15);
    assertThat(busqueda.isReversed()).as("Ordre invers")
        .isTrue();
    assertThat(busqueda.getOrdering()).as("Ordenació")
        .isEqualTo(AUTOR_ORDERING.POR_LIBROS);
    assertThat(busqueda.isSoloFavoritos()).as("Només favorits")
        .isTrue();
    assertThat(busqueda.getFiltro()).as("Filtre")
        .isEqualTo("rodoreda");
  }

  @ParameterizedTest
  @CsvSource({ "0, 10", "-1, 10", "1, 0", "1, -5" })
  void paginaLibro_paginacioInvalida_llancaPeticioIncorrecta(int numeroPagina,
      int porPagina) {
    assertThatThrownBy(() -> controller.paginaLibro(numeroPagina, porPagina, false, BOOK_ORDERING.POR_TITULO, null, null, null, null, null, false,
        false, false, null, null, null)).as("Una paginació invàlida s'ha de rebutjar")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void paginaElements_paginacioInvalida_llancaPeticioIncorrecta() {
    assertThatThrownBy(() -> controller.paginaAutores(0, 10, false, AUTOR_ORDERING.POR_AUTOR, false, null)).as("Autors amb pàgina zero")
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> controller.paginaGeneros(1, -1, false, null, false, null)).as("Gèneres amb mida negativa")
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> controller.paginaIdiomas(-3, 10, false, null, false, null)).as("Idiomes amb pàgina negativa")
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> controller.paginaAutores(0)).as("Rànquing d'autors amb mida zero")
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void paginaAutoresTop_numeroDElements_delegaAlServei() {
    Pagina<Autor> top = new Pagina<>();
    when(bibliotecaService.getTopAutores(5)).thenReturn(top);

    assertThat(controller.paginaAutores(5)
        .getBody()).as("El rànquing ha de venir del servei")
        .isSameAs(top);
  }
}
