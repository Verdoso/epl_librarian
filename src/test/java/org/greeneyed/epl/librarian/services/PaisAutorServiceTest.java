package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.LimiteExcedido;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.ResultadoPais;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Tests unitarios de {@link PaisAutorService} con la biblioteca, la base de
 * datos y Wikidata simuladas.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaisAutorServiceTest {

  private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

  @Mock
  private BibliotecaService bibliotecaService;

  @Mock
  private PaisesAutoresRepositorio repositorio;

  @Mock
  private ConsultaWikidata consultaWikidata;

  @Mock
  private SemillaPaisesAutores semilla;

  @Mock
  private ContinentesService continentesService;

  @Mock
  private CorreccionesPaisesAutores correcciones;

  private PaisAutorService servicio;

  @BeforeEach
  void setUp() {
    servicio = creaServicio(true);
  }

  private PaisAutorService creaServicio(boolean busquedaHabilitada) {
    PaisAutorService nuevo = new PaisAutorService(bibliotecaService, repositorio, consultaWikidata, semilla, continentesService, correcciones,
        busquedaHabilitada);
    nuevo.pausaEntreLotes = Duration.ZERO;
    return nuevo;
  }

  private static PaisAutor guardado(String nombre,
      String pais,
      EstadoPaisAutor estado,
      LocalDateTime actualizado) {
    return new PaisAutor(nombre, null, pais, estado, actualizado);
  }

  /** Wikidata encuentra el país de todos los nombres: "País de " + nombre. */
  private void wikidataEncuentraTodos() throws IOException {
    when(consultaWikidata.buscaPaises(anyCollection())).thenAnswer(invocacion -> {
      Collection<String> nombres = invocacion.getArgument(0);
      return nombres.stream()
          .collect(Collectors.toMap(nombre -> nombre, nombre -> new ResultadoPais("Q1", "País de " + nombre, EstadoPaisAutor.ENCONTRADO)));
    });
  }

  @Test
  void necesitaBusqueda_enLaListaInicial_devuelveFalsoAunqueSeaAntiguo() {
    assertThat(PaisAutorService.necesitaBusqueda(null, true, AHORA)).as("Un autor de la lista inicial no se busca")
        .isFalse();
    assertThat(PaisAutorService.necesitaBusqueda(guardado("A", null, EstadoPaisAutor.AMBIGUO, AHORA.minusYears(5)), true, AHORA))
        .as("Ni siquiera si el usuario no lo encontró hace tiempo")
        .isFalse();
  }

  @Test
  void necesitaBusqueda_sinGuardar_devuelveCierto() {
    assertThat(PaisAutorService.necesitaBusqueda(null, false, AHORA)).as("Un autor nunca buscado")
        .isTrue();
  }

  @Test
  void necesitaBusqueda_encontradoOManual_devuelveFalso() {
    assertThat(PaisAutorService.necesitaBusqueda(guardado("A", "España", EstadoPaisAutor.ENCONTRADO, AHORA.minusYears(5)), false, AHORA))
        .as("Un autor encontrado no se vuelve a buscar")
        .isFalse();
    assertThat(PaisAutorService.necesitaBusqueda(guardado("A", "España", EstadoPaisAutor.MANUAL, AHORA.minusYears(5)), false, AHORA))
        .as("Un país fijado a mano no se vuelve a buscar")
        .isFalse();
  }

  @Test
  void necesitaBusqueda_noEncontradoReciente_devuelveFalso() {
    assertThat(PaisAutorService.necesitaBusqueda(guardado("A", null, EstadoPaisAutor.NO_ENCONTRADO, AHORA.minusDays(10)), false, AHORA))
        .as("Un no encontrado reciente espera")
        .isFalse();
  }

  @Test
  void necesitaBusqueda_ambiguoAntiguo_devuelveCierto() {
    assertThat(PaisAutorService.necesitaBusqueda(guardado("A", null, EstadoPaisAutor.AMBIGUO, AHORA.minus(PaisAutorService.REINTENTO_NO_ENCONTRADOS)
        .minusDays(1)), false, AHORA)).as("Un ambiguo antiguo se vuelve a buscar")
        .isTrue();
  }

  @Test
  void normalizaPais_espaciosYControl_devuelvePaisLimpio() {
    assertThat(PaisAutorService.normalizaPais("  Reino\tUnido \u0007 ")).as("Espacios y caracteres de control")
        .isEqualTo("Reino Unido");
    assertThat(PaisAutorService.normalizaPais("   ")).as("Un país en blanco queda nulo")
        .isNull();
    assertThat(PaisAutorService.normalizaPais(null)).as("Un país nulo queda nulo")
        .isNull();
  }

  @Test
  void normalizaPais_demasiadoLargo_lanzaExcepcion() {
    String largo = "x".repeat(PaisAutorService.LONGITUD_MAXIMA_PAIS + 1);

    assertThatThrownBy(() -> PaisAutorService.normalizaPais(largo)).as("País demasiado largo")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void fijaPaisManual_autorExistente_guardaManualYAsignaPais() {
    when(bibliotecaService.existeAutor("Mercè Rodoreda")).thenReturn(true);

    String pais = servicio.fijaPaisManual("Mercè Rodoreda", " España ");

    ArgumentCaptor<PaisAutor> guardadoCaptor = ArgumentCaptor.forClass(PaisAutor.class);
    verify(repositorio).guardaManual(guardadoCaptor.capture());
    assertThat(pais).as("País normalizado")
        .isEqualTo("España");
    assertThat(guardadoCaptor.getValue()).as("Se guarda como manual")
        .extracting(PaisAutor::nombre, PaisAutor::pais, PaisAutor::estado)
        .containsExactly("Mercè Rodoreda", "España", EstadoPaisAutor.MANUAL);
    verify(bibliotecaService).asignaPaisesAutores(Map.of("Mercè Rodoreda", "España"));
    verify(correcciones).registra("Mercè Rodoreda", "España");
  }

  @Test
  void fijaPaisManual_paisVacio_borraElPaisParaVolverABuscarlo() {
    when(bibliotecaService.existeAutor("Mercè Rodoreda")).thenReturn(true);

    String pais = servicio.fijaPaisManual("Mercè Rodoreda", "");

    Map<String, String> sinPais = new HashMap<>();
    sinPais.put("Mercè Rodoreda", null);
    assertThat(pais).as("Sin país")
        .isNull();
    verify(repositorio).borra("Mercè Rodoreda");
    verify(repositorio, never()).guardaManual(any());
    verify(bibliotecaService).asignaPaisesAutores(sinPais);
    verify(correcciones).registra("Mercè Rodoreda", null);
  }

  @Test
  void fijaPaisManual_paisVacioConListaInicial_vuelveAlDeLaListaYQuitaLaCorreccion() {
    when(bibliotecaService.existeAutor("Mercè Rodoreda")).thenReturn(true);
    when(semilla.entradas()).thenReturn(Map.of("Mercè Rodoreda", guardado("Mercè Rodoreda", "España", EstadoPaisAutor.ENCONTRADO, AHORA)));

    String pais = servicio.fijaPaisManual("Mercè Rodoreda", "  ");

    assertThat(pais).as("País de la lista inicial")
        .isEqualTo("España");
    verify(correcciones).registra("Mercè Rodoreda", null);
    verify(bibliotecaService).asignaPaisesAutores(Map.of("Mercè Rodoreda", "España"));
  }

  @Test
  void fijaPaisManual_autorDesconocido_lanzaExcepcionSinGuardar() {
    when(bibliotecaService.existeAutor("Nadie")).thenReturn(false);

    assertThatThrownBy(() -> servicio.fijaPaisManual("Nadie", "España")).as("Autor que no existe")
        .isInstanceOf(NoSuchElementException.class);
    verify(repositorio, never()).guardaManual(any());
    verify(correcciones, never()).registra(any(), any());
  }

  @Test
  void alRecopilarAutores_busquedaDeshabilitada_asignaGuardadosSinConsultarWikidata() throws IOException {
    PaisAutorService deshabilitado = creaServicio(false);
    when(repositorio.leeTodos()).thenReturn(Map.of("Mercè Rodoreda", guardado("Mercè Rodoreda", "España", EstadoPaisAutor.ENCONTRADO, AHORA),
        "John Smith", guardado("John Smith", null, EstadoPaisAutor.AMBIGUO, AHORA)));

    deshabilitado.alRecopilarAutores(new AutoresRecopiladosEvent());

    verify(bibliotecaService).asignaPaisesAutores(Map.of("Mercè Rodoreda", "España"));
    verify(continentesService).asignaConocidos();
    verify(consultaWikidata, never()).buscaPaises(anyCollection());
  }

  @Test
  void buscaPendientes_sinAutoresPendientes_buscaLosContinentesDeLaListaYLosGuardados() throws Exception {
    PaisAutor deSemilla = guardado("Isaac Asimov", "Estados Unidos", EstadoPaisAutor.ENCONTRADO, AHORA);
    PaisAutor deSemillaCorregido = guardado("Mercè Rodoreda", "España", EstadoPaisAutor.ENCONTRADO, AHORA);
    PaisAutor manual = guardado("Mercè Rodoreda", "Cataluña", EstadoPaisAutor.MANUAL, AHORA);
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(List.of("Isaac Asimov", "Mercè Rodoreda"));
    when(semilla.entradas()).thenReturn(Map.of("Isaac Asimov", deSemilla, "Mercè Rodoreda", deSemillaCorregido));
    when(repositorio.leeTodos()).thenReturn(Map.of("Mercè Rodoreda", manual));

    servicio.buscaPendientes();

    ArgumentCaptor<Collection<PaisAutor>> paises = ArgumentCaptor.forClass(Collection.class);
    verify(continentesService).buscaPendientes(paises.capture());
    assertThat(paises.getValue()).as("Los de la lista inicial y los guardados, con prioridad de los guardados")
        .containsExactlyInAnyOrder(deSemilla, manual);
    verify(consultaWikidata, never()).buscaPaises(anyCollection());
  }

  @Test
  void buscaPendientes_errorBuscandoAutores_noBuscaContinentes() throws Exception {
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(List.of("Isaac Asimov"));
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(consultaWikidata.buscaPaises(anyCollection())).thenThrow(new IOException("Wikidata no responde"));

    servicio.buscaPendientes();

    verify(continentesService, never()).buscaPendientes(anyCollection());
  }

  @Test
  void buscaPendientes_errorBuscandoContinentes_noLanzaExcepcion() throws Exception {
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(List.of());
    when(repositorio.leeTodos()).thenReturn(Map.of());
    doThrow(new IOException("Wikidata no responde")).when(continentesService)
        .buscaPendientes(anyCollection());

    assertThatCode(() -> servicio.buscaPendientes()).as("El error se registra y no se propaga")
        .doesNotThrowAnyException();
  }

  @Test
  void buscaPendientes_autoresSinBuscar_consultaPorLotesGuardaYAsigna() throws IOException {
    List<String> nombres = IntStream.range(0, PaisAutorService.TAMANO_LOTE + 5)
        .mapToObj(indice -> "Autor " + indice)
        .toList();
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(nombres);
    when(repositorio.leeTodos()).thenReturn(Map.of("Autor 0", guardado("Autor 0", "España", EstadoPaisAutor.ENCONTRADO, AHORA)));
    when(repositorio.lee(anyCollection())).thenReturn(Map.of());
    wikidataEncuentraTodos();

    servicio.buscaPendientes();

    ArgumentCaptor<Collection<String>> lotes = ArgumentCaptor.forClass(Collection.class);
    verify(consultaWikidata, times(2)).buscaPaises(lotes.capture());
    assertThat(lotes.getAllValues()).as("Dos lotes sin el autor ya encontrado")
        .extracting(Collection::size)
        .containsExactly(PaisAutorService.TAMANO_LOTE, 4);
    assertThat(lotes.getAllValues()
        .get(0)).as("El autor encontrado no se vuelve a buscar")
        .doesNotContain("Autor 0");
    verify(repositorio, times(2)).guardaBusqueda(anyList());
    verify(bibliotecaService, times(2)).asignaPaisesAutores(any());
  }

  @Test
  void buscaPendientes_errorDeWikidata_detieneLaBusquedaSinLanzarExcepcion() throws IOException {
    List<String> nombres = IntStream.range(0, PaisAutorService.TAMANO_LOTE * 2)
        .mapToObj(indice -> "Autor " + indice)
        .toList();
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(nombres);
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(consultaWikidata.buscaPaises(anyCollection())).thenThrow(new IOException("Wikidata no responde"));

    servicio.buscaPendientes();

    verify(consultaWikidata, times(1)).buscaPaises(anyCollection());
    verify(repositorio, never()).guardaBusqueda(anyList());
  }

  @Test
  void buscaPendientes_limiteExcedido_esperaYReintentaElLote() throws IOException {
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(List.of("Isaac Asimov"));
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(repositorio.lee(anyCollection())).thenReturn(Map.of());
    when(consultaWikidata.buscaPaises(anyCollection())).thenThrow(new LimiteExcedido(Duration.ZERO))
        .thenReturn(Map.of("Isaac Asimov", new ResultadoPais("Q34981", "Estados Unidos", EstadoPaisAutor.ENCONTRADO)));

    servicio.buscaPendientes();

    verify(consultaWikidata, times(2)).buscaPaises(anyCollection());
    verify(repositorio).guardaBusqueda(anyList());
  }

  @Test
  void buscaPendientes_paisFijadoAManoDuranteLaConsulta_asignaElGuardado() throws IOException {
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(List.of("Isaac Asimov"));
    when(repositorio.leeTodos()).thenReturn(Map.of());
    wikidataEncuentraTodos();
    when(repositorio.lee(anyCollection())).thenReturn(Map.of("Isaac Asimov", guardado("Isaac Asimov", "Rusia", EstadoPaisAutor.MANUAL, AHORA)));

    servicio.buscaPendientes();

    verify(bibliotecaService).asignaPaisesAutores(Map.of("Isaac Asimov", "Rusia"));
  }

  @Test
  void alRecopilarAutores_listaInicialYGuardados_asignaAmbosConPrioridadDeLosGuardados() {
    PaisAutorService deshabilitado = creaServicio(false);
    when(semilla.entradas()).thenReturn(Map.of("Isaac Asimov", guardado("Isaac Asimov", "Estados Unidos", EstadoPaisAutor.ENCONTRADO, AHORA),
        "Mercè Rodoreda", guardado("Mercè Rodoreda", "España", EstadoPaisAutor.ENCONTRADO, AHORA), "John Smith",
        guardado("John Smith", null, EstadoPaisAutor.AMBIGUO, AHORA)));
    when(repositorio.leeTodos()).thenReturn(Map.of("Isaac Asimov", guardado("Isaac Asimov", "Rusia", EstadoPaisAutor.MANUAL, AHORA)));

    deshabilitado.alRecopilarAutores(new AutoresRecopiladosEvent());

    verify(bibliotecaService).asignaPaisesAutores(Map.of("Isaac Asimov", "Rusia", "Mercè Rodoreda", "España"));
  }

  @Test
  void buscaPendientes_autoresDeLaListaInicial_soloBuscaLosNuevos() throws IOException {
    when(bibliotecaService.nombresAutoresPorPrioridad()).thenReturn(List.of("Isaac Asimov", "John Smith", "Autor nuevo"));
    when(semilla.entradas()).thenReturn(Map.of("Isaac Asimov", guardado("Isaac Asimov", "Estados Unidos", EstadoPaisAutor.ENCONTRADO, AHORA),
        "John Smith", guardado("John Smith", null, EstadoPaisAutor.AMBIGUO, AHORA.minusYears(5))));
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(repositorio.lee(anyCollection())).thenReturn(Map.of());
    wikidataEncuentraTodos();

    servicio.buscaPendientes();

    verify(consultaWikidata).buscaPaises(List.of("Autor nuevo"));
  }

  @Test
  void fijaPaisManual_paisVacioDeAutorDeLaListaInicial_vuelveAlPaisDeLaLista() {
    when(bibliotecaService.existeAutor("Isaac Asimov")).thenReturn(true);
    when(semilla.entradas()).thenReturn(Map.of("Isaac Asimov", guardado("Isaac Asimov", "Estados Unidos", EstadoPaisAutor.ENCONTRADO, AHORA)));

    String pais = servicio.fijaPaisManual("Isaac Asimov", " ");

    assertThat(pais).as("Vuelve al país de la lista inicial")
        .isEqualTo("Estados Unidos");
    verify(repositorio).borra("Isaac Asimov");
    verify(bibliotecaService).asignaPaisesAutores(Map.of("Isaac Asimov", "Estados Unidos"));
  }
}
