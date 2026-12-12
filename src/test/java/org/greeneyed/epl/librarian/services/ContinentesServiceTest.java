package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoContinentes;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Tests unitarios de {@link ContinentesService}, con Wikidata y la base de
 * datos simuladas.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ContinentesServiceTest {

  private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

  @Mock
  private BibliotecaService bibliotecaService;

  @Mock
  private ContinentesPaisesRepositorio repositorio;

  @Mock
  private ConsultaWikidata consultaWikidata;

  @Mock
  private ListaContinentes lista;

  @TempDir
  Path directorio;

  private ContinentesService servicio;

  @BeforeEach
  void setUp() {
    servicio = creaServicio("");
  }

  private ContinentesService creaServicio(String ficheroDesarrollo) {
    ContinentesService nuevo = new ContinentesService(bibliotecaService, repositorio, consultaWikidata, lista, ficheroDesarrollo);
    nuevo.pausaEntreLotes = Duration.ZERO;
    return nuevo;
  }

  private static PaisAutor encontrado(String nombre,
      String id,
      String pais) {
    return new PaisAutor(nombre, id, pais, EstadoPaisAutor.ENCONTRADO, AHORA);
  }

  private static ContinentesPais revisado(String pais,
      String... continentes) {
    return new ContinentesPais(pais, List.of(continentes), EstadoContinentes.REVISADO, null);
  }

  private static SortedSet<String> continentes(String... continentes) {
    return new TreeSet<>(Set.of(continentes));
  }

  @Test
  void necesitaBusqueda_paisDeLaLista_noSeBusca() {
    assertThat(ContinentesService.necesitaBusqueda(null, true, AHORA)).as("La lista distribuida manda")
        .isFalse();
  }

  @Test
  void necesitaBusqueda_paisNuncaBuscado_seBusca() {
    assertThat(ContinentesService.necesitaBusqueda(null, false, AHORA)).as("País nuevo")
        .isTrue();
  }

  @Test
  void necesitaBusqueda_noEncontradoHaceTiempo_seVuelveABuscar() {
    ContinentesPais antiguo = new ContinentesPais("Rusa", List.of(), EstadoContinentes.NO_ENCONTRADO, AHORA.minusDays(91));
    ContinentesPais reciente = new ContinentesPais("Rusa", List.of(), EstadoContinentes.NO_ENCONTRADO, AHORA.minusDays(10));
    ContinentesPais encontrado = new ContinentesPais("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO, AHORA.minusYears(5));

    assertThat(ContinentesService.necesitaBusqueda(antiguo, false, AHORA)).as("No encontrado hace más de 90 días")
        .isTrue();
    assertThat(ContinentesService.necesitaBusqueda(reciente, false, AHORA)).as("No encontrado hace poco")
        .isFalse();
    assertThat(ContinentesService.necesitaBusqueda(encontrado, false, AHORA)).as("Encontrado")
        .isFalse();
  }

  @Test
  void conocidos_listaYGuardados_prioridadDeLaListaSinPaisesVacios() {
    Map<String, ContinentesPais> deLista = Map.of("Rusia", revisado("Rusia", "Europa"));
    Map<String, ContinentesPais> guardados = Map.of("Rusia",
        new ContinentesPais("Rusia", List.of("Asia", "Europa"), EstadoContinentes.ENCONTRADO, AHORA), "Fiyi",
        new ContinentesPais("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO, AHORA), "Rusa",
        new ContinentesPais("Rusa", List.of(), EstadoContinentes.NO_ENCONTRADO, AHORA));

    assertThat(ContinentesService.conocidos(deLista, guardados)).as("La lista revisada manda y los países sin continente no se incluyen")
        .isEqualTo(Map.of("Rusia", List.of("Europa"), "Fiyi", List.of("Oceanía")));
  }

  @Test
  void autoresPorPais_variosAutores_tomaComoMaximoTresPorPaisSoloEncontrados() {
    List<PaisAutor> autores = IntStream.range(0, 5)
        .mapToObj(indice -> encontrado("Autor " + indice, "Q" + indice, "Francia, Japón"))
        .collect(Collectors.toList());
    autores.add(new PaisAutor("Manual", null, "Atlántida", EstadoPaisAutor.MANUAL, AHORA));

    Map<String, List<String>> resultado = ContinentesService.autoresPorPais(autores, pais -> !"Japón".equals(pais));

    assertThat(resultado).as("Tres autores por país, sin los excluidos ni los fijados a mano")
        .isEqualTo(Map.of("Francia", List.of("Q0", "Q1", "Q2")));
  }

  @Test
  void buscaPendientes_paisesNuevos_buscaGuardaYAsigna() throws Exception {
    when(lista.entradas()).thenReturn(Map.of("España", revisado("España", "Europa")));
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(consultaWikidata.buscaContinentes(anyCollection())).thenReturn(Map.of("Fiyi", continentes("Oceanía")));

    servicio.buscaPendientes(
        List.of(encontrado("Mercè Rodoreda", "Q1", "España"), encontrado("Autor fiyiano", "Q2", "Fiyi"), encontrado("Autora rara", "Q3", "Rusa")));

    verify(consultaWikidata).buscaContinentes(List.of("Q2", "Q3"));
    ArgumentCaptor<Collection<ContinentesPais>> guardados = ArgumentCaptor.forClass(Collection.class);
    verify(repositorio).guarda(guardados.capture());
    assertThat(guardados.getValue()).as("Se guardan los encontrados y los no encontrados, sin los de la lista")
        .extracting(ContinentesPais::pais, ContinentesPais::continentes, ContinentesPais::estado)
        .containsExactlyInAnyOrder(tuple("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO),
            tuple("Rusa", List.of(), EstadoContinentes.NO_ENCONTRADO));
    verify(bibliotecaService).asignaContinentesPaises(anyMap());
  }

  @Test
  void buscaPendientes_muchosPaises_consultaPorLotes() throws Exception {
    when(lista.entradas()).thenReturn(Map.of());
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(consultaWikidata.buscaContinentes(anyCollection())).thenReturn(Map.of());
    List<PaisAutor> autores = IntStream.range(0, ContinentesService.PAISES_POR_LOTE + 1)
        .mapToObj(indice -> encontrado("Autor " + indice, "Q" + indice, "País " + indice))
        .toList();

    servicio.buscaPendientes(autores);

    verify(consultaWikidata, times(2)).buscaContinentes(anyCollection());
  }

  @Test
  void buscaPendientes_todosConocidos_noConsultaWikidata() throws Exception {
    when(lista.entradas()).thenReturn(Map.of("España", revisado("España", "Europa")));
    when(repositorio.leeTodos()).thenReturn(Map.of());

    servicio.buscaPendientes(List.of(encontrado("Mercè Rodoreda", "Q1", "España")));

    verify(consultaWikidata, never()).buscaContinentes(anyCollection());
    verify(repositorio, never()).guarda(anyCollection());
  }

  @Test
  void buscaPendientes_errorDeWikidata_lanzaLaExcepcionSinGuardar() throws Exception {
    when(lista.entradas()).thenReturn(Map.of());
    when(repositorio.leeTodos()).thenReturn(Map.of());
    when(consultaWikidata.buscaContinentes(anyCollection())).thenThrow(new IOException("Wikidata no responde"));

    assertThatThrownBy(() -> servicio.buscaPendientes(List.of(encontrado("Autor", "Q1", "Fiyi")))).as("El error se propaga a quien lanza la búsqueda")
        .isInstanceOf(IOException.class);
    verify(repositorio, never()).guarda(anyCollection());
  }

  @Test
  void buscaPendientes_enDesarrollo_anadeAlFicheroLosPaisesQueFaltan() throws Exception {
    Path fichero = directorio.resolve("continentes.tsv");
    ListaContinentes.escribe(List.of(revisado("España", "Europa")), fichero);
    ContinentesService desarrollo = creaServicio(fichero.toString());
    when(lista.entradas()).thenReturn(Map.of("España", revisado("España", "Europa")));
    when(repositorio.leeTodos()).thenReturn(Map.of())
        .thenReturn(Map.of("Fiyi", new ContinentesPais("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO, AHORA)));
    when(consultaWikidata.buscaContinentes(anyCollection())).thenReturn(Map.of("Fiyi", continentes("Oceanía")));

    desarrollo.buscaPendientes(List.of(encontrado("Mercè Rodoreda", "Q1", "España"), encontrado("Autor fiyiano", "Q2", "Fiyi"),
        new PaisAutor("Manual", null, "Atlántida", EstadoPaisAutor.MANUAL, AHORA)));

    assertThat(ListaContinentes.lee(fichero)).as("Se conservan los revisados y se añaden los nuevos pendientes de revisar")
        .containsEntry("España", revisado("España", "Europa"))
        .containsEntry("Fiyi", new ContinentesPais("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO, null))
        .containsEntry("Atlántida", new ContinentesPais("Atlántida", List.of(), EstadoContinentes.NO_ENCONTRADO, null));
  }

  @Test
  void buscaPendientes_fueraDeDesarrollo_noEscribeFicheros() throws Exception {
    when(lista.entradas()).thenReturn(Map.of("España", revisado("España", "Europa")));
    when(repositorio.leeTodos()).thenReturn(Map.of());

    servicio.buscaPendientes(List.of(encontrado("Mercè Rodoreda", "Q1", "España")));

    assertThat(directorio).as("Sin la propiedad de desarrollo no se escribe nada")
        .isEmptyDirectory();
  }

  @Test
  void asignaConocidos_listaYGuardados_losAsignaALaBiblioteca() {
    when(lista.entradas()).thenReturn(Map.of("España", revisado("España", "Europa")));
    when(repositorio.leeTodos()).thenReturn(Map.of("Fiyi", new ContinentesPais("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO, AHORA)));

    servicio.asignaConocidos();

    verify(bibliotecaService).asignaContinentesPaises(Map.of("España", List.of("Europa"), "Fiyi", List.of("Oceanía")));
  }
}
