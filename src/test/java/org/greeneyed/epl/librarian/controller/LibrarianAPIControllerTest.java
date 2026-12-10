package org.greeneyed.epl.librarian.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.NoSuchElementException;

import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.CambioPaisAutor;
import org.greeneyed.epl.librarian.model.DatosLibro;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.model.Pagina;
import org.greeneyed.epl.librarian.model.Pais;
import org.greeneyed.epl.librarian.model.Sumario;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.BibliotecaService.AUTOR_ORDERING;
import org.greeneyed.epl.librarian.services.BibliotecaService.BOOK_ORDERING;
import org.greeneyed.epl.librarian.services.DataLoaderService;
import org.greeneyed.epl.librarian.services.PaisAutorService;
import org.greeneyed.epl.librarian.services.model.BusquedaElemento;
import org.greeneyed.epl.librarian.services.model.BusquedaLibro;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre.LIBRO_CALIBRE_ORDERING;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tests unitarios de {@link LibrarianAPIController}.
 */
@ExtendWith(MockitoExtension.class)
class LibrarianAPIControllerTest {

  @Mock
  private BibliotecaService bibliotecaService;

  @Mock
  private DataLoaderService dataLoaderService;

  @Mock
  private ApplicationContext applicationContext;

  @Mock
  private PaisAutorService paisAutorService;

  private LibrarianAPIController controller;

  @BeforeEach
  void setUp() {
    controller = new LibrarianAPIController(bibliotecaService, dataLoaderService, paisAutorService, applicationContext);
  }

  @Test
  void sumario_bibliotecaCargada_devuelveSumarioDelServicio() {
    Sumario sumario = Sumario.builder()
        .libros(3)
        .build();
    when(bibliotecaService.getSumario()).thenReturn(sumario);

    ResponseEntity<Sumario> respuesta = controller.sumario();

    assertThat(respuesta.getStatusCode()).as("Código de respuesta")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("El sumario debe venir del servicio")
        .isSameAs(sumario);
  }

  @Test
  void updateCalibre_cualquierLlamada_actualizaConReinicio() {
    ResponseEntity<String> respuesta = controller.updateCalibre();

    verify(bibliotecaService).updateCalibre(true);
    assertThat(respuesta.getBody()).as("Cuerpo de la respuesta")
        .isEqualTo("OK");
  }

  @Test
  void updateData_datosNuevos_devuelveOk() throws IOException {
    when(dataLoaderService.loadData()).thenReturn(true);

    ResponseEntity<String> respuesta = controller.updateData();

    assertThat(respuesta.getStatusCode()).as("Con datos nuevos la respuesta es OK")
        .isEqualTo(HttpStatus.OK);
  }

  @Test
  void updateData_sinDatosNuevos_devuelveNotModified() throws IOException {
    when(dataLoaderService.loadData()).thenReturn(false);

    ResponseEntity<String> respuesta = controller.updateData();

    assertThat(respuesta.getStatusCode()).as("Sin datos nuevos la respuesta es 304")
        .isEqualTo(HttpStatus.NOT_MODIFIED);
  }

  @Test
  void updateData_errorDeLectura_devuelveErrorInterno() throws IOException {
    when(dataLoaderService.loadData()).thenThrow(new IOException("Sin datos"));

    ResponseEntity<String> respuesta = controller.updateData();

    assertThat(respuesta.getStatusCode()).as("Un error de carga debe devolver 500")
        .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(respuesta.getBody()).as("El cuerpo debe contener el mensaje del error")
        .isEqualTo("Sin datos");
  }

  @Test
  void paginaLibro_conFiltroFecha_construyeBusquedaConFechaLocal() {
    Pagina<Libro> pagina = new Pagina<>();
    ArgumentCaptor<BusquedaLibro> captor = ArgumentCaptor.forClass(BusquedaLibro.class);
    when(bibliotecaService.paginaLibros(captor.capture())).thenReturn(pagina);
    LocalDate fecha = LocalDate.of(2022, 6, 30);
    long fechaMillis = fecha.atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli();

    ResponseEntity<Pagina<Libro>> respuesta = controller.paginaLibro(2, 20, true, BOOK_ORDERING.POR_AUTOR, "titulo", "coleccion", "autor", "idioma",
        "genero", true, false, true, Boolean.TRUE, Boolean.FALSE, fechaMillis);

    assertThat(respuesta.getBody()).as("La página debe venir del servicio")
        .isSameAs(pagina);
    BusquedaLibro busqueda = captor.getValue();
    assertThat(busqueda.getFiltroFecha()).as("La fecha en milisegundos se debe convertir a fecha local")
        .isEqualTo(fecha);
    assertThat(busqueda.getNumeroPagina()).as("Número de página")
        .isEqualTo(2);
    assertThat(busqueda.getPorPagina()).as("Elementos por página")
        .isEqualTo(20);
    assertThat(busqueda.isReversed()).as("Orden inverso")
        .isTrue();
    assertThat(busqueda.getOrdering()).as("Ordenación")
        .isEqualTo(BOOK_ORDERING.POR_AUTOR);
    assertThat(busqueda.getFiltroTitulo()).as("Filtro de título")
        .isEqualTo("titulo");
    assertThat(busqueda.getFiltroColeccion()).as("Filtro de colección")
        .isEqualTo("coleccion");
    assertThat(busqueda.getFiltroAutor()).as("Filtro de autor")
        .isEqualTo("autor");
    assertThat(busqueda.getFiltroIdioma()).as("Filtro de idioma")
        .isEqualTo("idioma");
    assertThat(busqueda.getFiltroGenero()).as("Filtro de género")
        .isEqualTo("genero");
    assertThat(busqueda.isSoloAutoresFavoritos()).as("Solo autores favoritos")
        .isTrue();
    assertThat(busqueda.isSoloIdiomasFavoritos()).as("Solo idiomas favoritos")
        .isFalse();
    assertThat(busqueda.isSoloGenerosFavoritos()).as("Solo géneros favoritos")
        .isTrue();
    assertThat(busqueda.getSoloNoEnPropiedad()).as("Solo no en propiedad")
        .isTrue();
    assertThat(busqueda.getOcultarDescartados()).as("Ocultar descartados")
        .isFalse();
  }

  @Test
  void paginaLibro_sinFiltroFecha_construyeBusquedaSinFecha() {
    ArgumentCaptor<BusquedaLibro> captor = ArgumentCaptor.forClass(BusquedaLibro.class);
    when(bibliotecaService.paginaLibros(captor.capture())).thenReturn(new Pagina<>());

    controller.paginaLibro(1, 10, false, BOOK_ORDERING.POR_TITULO, null, null, null, null, null, false, false, false, null, null, null);

    assertThat(captor.getValue()
        .getFiltroFecha()).as("Sin filtro de fecha, la fecha debe ser nula")
        .isNull();
  }

  @Test
  void paginaAutores_parametrosDeBusqueda_construyeBusquedaElemento() {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<BusquedaElemento<Autor>> captor = ArgumentCaptor.forClass(BusquedaElemento.class);
    when(bibliotecaService.paginaAutor(captor.capture())).thenReturn(new Pagina<>());

    controller.paginaAutores(3, 15, true, AUTOR_ORDERING.POR_LIBROS, true, "rodoreda", null);

    BusquedaElemento<Autor> busqueda = captor.getValue();
    assertThat(busqueda.getNumeroPagina()).as("Número de página")
        .isEqualTo(3);
    assertThat(busqueda.getPorPagina()).as("Elementos por página")
        .isEqualTo(15);
    assertThat(busqueda.isReversed()).as("Orden inverso")
        .isTrue();
    assertThat(busqueda.getOrdering()).as("Ordenación")
        .isEqualTo(AUTOR_ORDERING.POR_LIBROS);
    assertThat(busqueda.isSoloFavoritos()).as("Solo favoritos")
        .isTrue();
    assertThat(busqueda.getFiltro()).as("Filtro")
        .isEqualTo("rodoreda");
  }

  @ParameterizedTest
  @CsvSource({ "0, 10", "-1, 10", "1, 0", "1, -5" })
  void paginaLibro_paginacionInvalida_lanzaPeticionIncorrecta(int numeroPagina,
      int porPagina) {
    assertThatThrownBy(() -> controller.paginaLibro(numeroPagina, porPagina, false, BOOK_ORDERING.POR_TITULO, null, null, null, null, null, false,
        false, false, null, null, null)).as("Una paginación inválida se debe rechazar")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void paginaElementos_paginacionInvalida_lanzaPeticionIncorrecta() {
    assertThatThrownBy(() -> controller.paginaAutores(0, 10, false, AUTOR_ORDERING.POR_AUTOR, false, null, null)).as("Autores con página cero")
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> controller.paginaGeneros(1, -1, false, null, false, null)).as("Géneros con tamaño negativo")
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> controller.paginaIdiomas(-3, 10, false, null, false, null)).as("Idiomas con página negativa")
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> controller.paginaAutores(0)).as("Ranking de autores con tamaño cero")
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void paginaAutoresTop_numeroDeElementos_delegaEnElServicio() {
    Pagina<Autor> top = new Pagina<>();
    when(bibliotecaService.getTopAutores(5)).thenReturn(top);

    assertThat(controller.paginaAutores(5)
        .getBody()).as("El ranking debe venir del servicio")
        .isSameAs(top);
  }

  @Test
  void paginaLibrosCalibre_parametrosValidos_construyeBusquedaConLosParametros() {
    Pagina<LibroCalibre> pagina = new Pagina<>();
    ArgumentCaptor<BusquedaLibroCalibre> captor = ArgumentCaptor.forClass(BusquedaLibroCalibre.class);
    when(bibliotecaService.paginaLibrosCalibre(captor.capture())).thenReturn(pagina);

    ResponseEntity<Pagina<LibroCalibre>> respuesta = controller.paginaLibrosCalibre(3, 25, true, LIBRO_CALIBRE_ORDERING.POR_AUTOR, "titulo",
        "coleccion", "autor", "idioma", "genero", true, true, false, true, true);

    assertThat(respuesta.getBody()).as("La página debe venir del servicio")
        .isSameAs(pagina);
    assertThat(captor.getValue()).as("La búsqueda debe contener los parámetros recibidos")
        .isEqualTo(new BusquedaLibroCalibre(3, 25, LIBRO_CALIBRE_ORDERING.POR_AUTOR, true, "titulo", "coleccion", "autor", "idioma", "genero", true,
            true, false, true, true));
  }

  @ParameterizedTest
  @CsvSource({ "0, 10", "1, 0" })
  void paginaLibrosCalibre_paginacionInvalida_lanzaPeticionIncorrecta(int numeroPagina,
      int porPagina) {
    assertThatThrownBy(() -> controller.paginaLibrosCalibre(numeroPagina, porPagina, false, LIBRO_CALIBRE_ORDERING.POR_TITULO, null, null, null, null,
        null, false, false, false, false, false)).as("Una paginación no positiva debe rechazarse")
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(bibliotecaService);
  }

  private static final String UUID_LIBRO = "0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4";

  @Test
  void guardaDatosLibroCalibre_datosValidos_devuelveDatosGuardados() {
    DatosLibro datos = new DatosLibro(4, "Muy bueno");
    when(bibliotecaService.guardaDatosLibroCalibre(UUID_LIBRO, datos)).thenReturn(datos);

    ResponseEntity<DatosLibro> respuesta = controller.guardaDatosLibroCalibre(UUID_LIBRO, datos);

    assertThat(respuesta.getStatusCode()).as("Código de respuesta")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("Datos guardados")
        .isSameAs(datos);
  }

  @Test
  void guardaDatosLibroCalibre_datosVacios_devuelveSinContenido() {
    DatosLibro datos = new DatosLibro(0, null);
    when(bibliotecaService.guardaDatosLibroCalibre(UUID_LIBRO, datos)).thenReturn(null);

    ResponseEntity<DatosLibro> respuesta = controller.guardaDatosLibroCalibre(UUID_LIBRO, datos);

    assertThat(respuesta.getStatusCode()).as("Sin datos guardados no hay contenido")
        .isEqualTo(HttpStatus.NO_CONTENT);
  }

  @ParameterizedTest
  @ValueSource(strings = { "1-1-1-1-1", "no-es-un-uuid", "0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4x", "../../etc" })
  void guardaDatosLibroCalibre_uuidNoValido_lanzaPeticionIncorrecta(String uuid) {
    DatosLibro datos = new DatosLibro(4, null);

    assertThatThrownBy(() -> controller.guardaDatosLibroCalibre(uuid, datos)).as("El uuid %s no es válido", uuid)
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void guardaDatosLibroCalibre_datosNoValidos_lanzaPeticionIncorrecta() {
    DatosLibro datos = new DatosLibro(9, null);
    when(bibliotecaService.guardaDatosLibroCalibre(UUID_LIBRO, datos)).thenThrow(new IllegalArgumentException("Puntuación no válida"));

    assertThatThrownBy(() -> controller.guardaDatosLibroCalibre(UUID_LIBRO, datos)).as("Datos no válidos")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void guardaDatosLibroCalibre_libroDesconocido_lanzaNoEncontrado() {
    DatosLibro datos = new DatosLibro(4, null);
    when(bibliotecaService.guardaDatosLibroCalibre(UUID_LIBRO, datos)).thenThrow(new NoSuchElementException("No existe"));

    assertThatThrownBy(() -> controller.guardaDatosLibroCalibre(UUID_LIBRO, datos)).as("Libro que no está en Calibre")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void paginaAutores_filtroPais_filtraTambienPorElPaisDelAutor() {
    @SuppressWarnings("unchecked")
    ArgumentCaptor<BusquedaElemento<Autor>> captor = ArgumentCaptor.forClass(BusquedaElemento.class);
    when(bibliotecaService.paginaAutor(captor.capture())).thenReturn(new Pagina<>());

    controller.paginaAutores(1, 15, false, AUTOR_ORDERING.POR_PAIS, false, null, "españa");

    assertThat(captor.getValue()
        .getAtributoFiltroAdicional()).as("El filtro adicional es el país")
        .isSameAs(Autor.AUTOR_PAIS);
    assertThat(captor.getValue()
        .getFiltroAdicional()).as("Texto del filtro de país")
        .isEqualTo("españa");
  }

  @Test
  void fijaPaisAutor_autorExistente_devuelvePaisGuardado() {
    when(paisAutorService.fijaPaisManual("Mercè Rodoreda", " España ")).thenReturn("España");

    ResponseEntity<CambioPaisAutor> respuesta = controller.fijaPaisAutor(new CambioPaisAutor("Mercè Rodoreda", " España "));

    assertThat(respuesta.getBody()).as("Devuelve el país normalizado")
        .isEqualTo(new CambioPaisAutor("Mercè Rodoreda", "España"));
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "   " })
  void fijaPaisAutor_nombreEnBlanco_lanzaPeticionIncorrecta(String nombre) {
    CambioPaisAutor cambio = new CambioPaisAutor(nombre, "España");

    assertThatThrownBy(() -> controller.fijaPaisAutor(cambio)).as("Nombre en blanco")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verifyNoInteractions(paisAutorService);
  }

  @Test
  void fijaPaisAutor_autorDesconocido_lanzaNoEncontrado() {
    when(paisAutorService.fijaPaisManual("Nadie", "España")).thenThrow(new NoSuchElementException("No hay ningún autor"));
    CambioPaisAutor cambio = new CambioPaisAutor("Nadie", "España");

    assertThatThrownBy(() -> controller.fijaPaisAutor(cambio)).as("Autor desconocido")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void fijaPaisAutor_paisDemasiadoLargo_lanzaPeticionIncorrecta() {
    String largo = "x".repeat(200);
    when(paisAutorService.fijaPaisManual("Mercè Rodoreda", largo)).thenThrow(new IllegalArgumentException("Demasiado largo"));
    CambioPaisAutor cambio = new CambioPaisAutor("Mercè Rodoreda", largo);

    assertThatThrownBy(() -> controller.fijaPaisAutor(cambio)).as("País demasiado largo")
        .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void paginaPaises_catalogoYCalibre_delegaEnElServicio() {
    Pagina<Pais> catalogo = new Pagina<>();
    Pagina<Pais> propios = new Pagina<>();
    when(bibliotecaService.getPaises(20, false)).thenReturn(catalogo);
    when(bibliotecaService.getPaises(20, true)).thenReturn(propios);

    assertThat(controller.paginaPaises(20)
        .getBody()).as("Países del catálogo")
        .isSameAs(catalogo);
    assertThat(controller.paginaPaisesPropios(20)
        .getBody()).as("Países de los libros en Calibre")
        .isSameAs(propios);
  }

  @Test
  void paginaPaises_tamanoCero_lanzaPeticionIncorrecta() {
    assertThatThrownBy(() -> controller.paginaPaises(0)).as("Tamaño cero")
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void paginaContinentes_catalogoYCalibre_delegaEnElServicio() {
    Pagina<Pais> catalogo = new Pagina<>();
    Pagina<Pais> propios = new Pagina<>();
    when(bibliotecaService.getContinentes(20, false)).thenReturn(catalogo);
    when(bibliotecaService.getContinentes(20, true)).thenReturn(propios);

    assertThat(controller.paginaContinentes(20)
        .getBody()).as("Continentes del catálogo")
        .isSameAs(catalogo);
    assertThat(controller.paginaContinentesPropios(20)
        .getBody()).as("Continentes de los libros en Calibre")
        .isSameAs(propios);
  }

  @Test
  void paginaContinentes_tamanoCero_lanzaPeticionIncorrecta() {
    assertThatThrownBy(() -> controller.paginaContinentesPropios(0)).as("Tamaño cero")
        .isInstanceOf(ResponseStatusException.class);
    verifyNoInteractions(bibliotecaService);
  }
}
