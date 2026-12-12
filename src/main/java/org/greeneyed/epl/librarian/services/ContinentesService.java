package org.greeneyed.epl.librarian.services;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoContinentes;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.Pais;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

/**
 * Mantiene los continentes de los países de los autores: los asigna desde la
 * lista distribuida con la aplicación ({@link ListaContinentes}) y desde la
 * base de datos de la aplicación, y busca en Wikidata los de los países nuevos
 * a partir de los autores encontrados de cada país.
 * <p>
 * En desarrollo, con la propiedad {@code actualizar_continentes} apuntando al
 * fichero de la lista en el código fuente, añade a ese fichero los países que
 * falten, pendientes de revisar, para incluirlos en la siguiente versión.
 */
@Service
@Slf4j
public class ContinentesService {

  /** Países que se buscan en cada consulta a Wikidata. */
  static final int PAISES_POR_LOTE = 10;

  /** Autores de cada país que se usan para identificarlo en Wikidata. */
  static final int AUTORES_POR_PAIS = 3;

  private final BibliotecaService bibliotecaService;
  private final ContinentesPaisesRepositorio repositorio;
  private final ConsultaWikidata consultaWikidata;
  private final ListaContinentes lista;
  private final Path ficheroDesarrollo;

  /**
   * Consulta de los continentes de los países de unos autores, como
   * {@link ConsultaWikidata#buscaContinentes(Collection)}.
   */
  @FunctionalInterface
  interface ConsultaContinentes {

    /**
     * Busca los continentes de los países de los autores indicados.
     *
     * @param idsAutores identificadores de Wikidata de los autores
     * @return continentes por país
     * @throws IOException          si falla la consulta
     * @throws InterruptedException si se interrumpe una espera entre reintentos
     */
    Map<String, SortedSet<String>> busca(Collection<String> idsAutores) throws IOException, InterruptedException;
  }

  /** Pausa entre lotes, para no saturar Wikidata. */
  Duration pausaEntreLotes = Duration.ofSeconds(1);

  /**
   * Crea el servicio.
   *
   * @param bibliotecaService biblioteca a la que se asignan los continentes
   * @param repositorio       continentes guardados de los países
   * @param consultaWikidata  consulta de los continentes en Wikidata
   * @param lista             lista de continentes distribuida con la aplicación
   * @param ficheroDesarrollo fichero de la lista en el código fuente que se
   *                          completa con los países nuevos, o vacío fuera de
   *                          desarrollo
   */
  @Autowired
  public ContinentesService(BibliotecaService bibliotecaService, ContinentesPaisesRepositorio repositorio, ConsultaWikidata consultaWikidata,
      ListaContinentes lista, @Value("${actualizar_continentes:}") String ficheroDesarrollo) {
    this.bibliotecaService = bibliotecaService;
    this.repositorio = repositorio;
    this.consultaWikidata = consultaWikidata;
    this.lista = lista;
    this.ficheroDesarrollo = ficheroDesarrollo == null || ficheroDesarrollo.isBlank() ? null : Path.of(ficheroDesarrollo.strip());
  }

  /**
   * Asigna a la biblioteca los continentes conocidos de los países: los de la
   * lista distribuida y los guardados.
   */
  public void asignaConocidos() {
    bibliotecaService.asignaContinentesPaises(conocidos(lista.entradas(), repositorio.leeTodos()));
  }

  /**
   * Busca en Wikidata los continentes de los países de los autores que no están
   * en la lista distribuida ni se han buscado antes, los guarda y los asigna. En
   * desarrollo, después, completa el fichero de la lista.
   *
   * @param paisesAutores país conocido de los autores, con su identificador de
   *                      Wikidata
   * @throws IOException          si falla la consulta o la escritura del fichero
   *                              de desarrollo
   * @throws InterruptedException si se interrumpe la pausa entre lotes
   */
  public void buscaPendientes(Collection<PaisAutor> paisesAutores) throws IOException, InterruptedException {
    Map<String, ContinentesPais> guardados = repositorio.leeTodos();
    Map<String, ContinentesPais> deLista = lista.entradas();
    LocalDateTime ahora = LocalDateTime.now();
    Map<String, List<String>> pendientes = autoresPorPais(paisesAutores,
        pais -> necesitaBusqueda(guardados.get(pais), deLista.containsKey(pais), ahora));
    if (!pendientes.isEmpty()) {
      log.info("Buscando en Wikidata el continente de {} países...", pendientes.size());
      repositorio.guarda(busca(consultaWikidata::buscaContinentes, pendientes, pausaEntreLotes).values());
      asignaConocidos();
    }
    if (ficheroDesarrollo != null) {
      actualizaFicheroDesarrollo(paisesAutores);
    }
  }

  /**
   * Indica si hay que buscar los continentes de un país.
   *
   * @param guardado continentes guardados del país, o nulo si no hay
   * @param enLista  si el país está en la lista distribuida
   * @param ahora    momento actual
   * @return cierto si no está en la lista y no se ha buscado nunca, o no se
   *         encontró hace tiempo
   */
  static boolean necesitaBusqueda(ContinentesPais guardado,
      boolean enLista,
      LocalDateTime ahora) {
    if (enLista) {
      return false;
    }
    return guardado == null || (guardado.estado() == EstadoContinentes.NO_ENCONTRADO && guardado.actualizado()
        .isBefore(ahora.minus(PaisAutorService.REINTENTO_NO_ENCONTRADOS)));
  }

  /**
   * Junta los continentes de la lista distribuida y los guardados; los de la
   * lista, revisados, tienen prioridad. Los países sin continente no se incluyen.
   *
   * @param deLista   continentes de la lista distribuida
   * @param guardados continentes guardados
   * @return continentes por país
   */
  static Map<String, List<String>> conocidos(Map<String, ContinentesPais> deLista,
      Map<String, ContinentesPais> guardados) {
    Map<String, List<String>> continentes = new HashMap<>();
    Stream.concat(guardados.values()
        .stream(),
        deLista.values()
            .stream())
        .forEach(continentesPais -> continentes.put(continentesPais.pais(), continentesPais.continentes()));
    continentes.values()
        .removeIf(List::isEmpty);
    return continentes;
  }

  /**
   * Agrupa los autores encontrados en Wikidata por país, con unos pocos por país
   * para identificarlo.
   *
   * @param paisesAutores país de los autores
   * @param incluido      países que se incluyen
   * @return identificadores de Wikidata de autores de cada país, por país
   */
  static Map<String, List<String>> autoresPorPais(Collection<PaisAutor> paisesAutores,
      Predicate<String> incluido) {
    Map<String, List<String>> autores = new LinkedHashMap<>();
    paisesAutores.stream()
        .filter(paisAutor -> paisAutor.estado() == EstadoPaisAutor.ENCONTRADO && paisAutor.idWikidata() != null)
        .forEach(paisAutor -> Pais.separa(paisAutor.pais())
            .stream()
            .filter(incluido)
            .map(pais -> autores.computeIfAbsent(pais, clave -> new ArrayList<>()))
            .filter(ids -> ids.size() < AUTORES_POR_PAIS)
            .forEach(ids -> ids.add(paisAutor.idWikidata())));
    return autores;
  }

  /**
   * Busca en Wikidata los continentes de varios países, por lotes.
   *
   * @param consulta       consulta de los continentes en Wikidata
   * @param autoresPorPais autores de cada país que se usan para identificarlo
   * @param pausa          pausa entre lotes
   * @return continentes de cada país buscado, incluidos los no encontrados
   * @throws IOException          si falla la consulta
   * @throws InterruptedException si se interrumpe la pausa entre lotes
   */
  static Map<String, ContinentesPais> busca(ConsultaContinentes consulta,
      Map<String, List<String>> autoresPorPais,
      Duration pausa) throws IOException, InterruptedException {
    List<String> paises = List.copyOf(autoresPorPais.keySet());
    Map<String, ContinentesPais> encontrados = new LinkedHashMap<>();
    for (int inicio = 0; inicio < paises.size(); inicio += PAISES_POR_LOTE) {
      if (inicio > 0) {
        Thread.sleep(pausa.toMillis());
      }
      List<String> lote = paises.subList(inicio, Math.min(inicio + PAISES_POR_LOTE, paises.size()));
      Map<String, SortedSet<String>> continentes = consulta.busca(lote.stream()
          .flatMap(pais -> autoresPorPais.get(pais)
              .stream())
          .toList());
      LocalDateTime ahora = LocalDateTime.now();
      lote.forEach(pais -> encontrados.put(pais, continentesDe(pais, continentes.get(pais), ahora)));
    }
    return encontrados;
  }

  private static ContinentesPais continentesDe(String pais,
      SortedSet<String> continentes,
      LocalDateTime ahora) {
    return continentes == null || continentes.isEmpty() ? new ContinentesPais(pais, List.of(), EstadoContinentes.NO_ENCONTRADO, ahora)
        : new ContinentesPais(pais, List.copyOf(continentes), EstadoContinentes.ENCONTRADO, ahora);
  }

  /**
   * Añade al fichero de la lista en el código fuente los países de los autores
   * que no están en él, con los continentes guardados, para revisarlos antes de
   * la siguiente versión.
   */
  private void actualizaFicheroDesarrollo(Collection<PaisAutor> paisesAutores) throws IOException {
    Map<String, ContinentesPais> enFichero = ListaContinentes.lee(ficheroDesarrollo);
    Map<String, ContinentesPais> guardados = repositorio.leeTodos();
    List<ContinentesPais> nuevos = paises(paisesAutores).stream()
        .filter(pais -> !enFichero.containsKey(pais))
        .map(pais -> guardados.getOrDefault(pais, new ContinentesPais(pais, List.of(), EstadoContinentes.NO_ENCONTRADO, null)))
        .toList();
    if (nuevos.isEmpty()) {
      log.debug("No hay países nuevos para {}", ficheroDesarrollo);
      return;
    }
    nuevos.forEach(continentesPais -> enFichero.put(continentesPais.pais(), continentesPais));
    ListaContinentes.escribe(enFichero.values(), ficheroDesarrollo);
    log.info("Añadidos a {} {} países pendientes de revisar: {}", ficheroDesarrollo, nuevos.size(), nuevos.stream()
        .map(ContinentesPais::pais)
        .collect(Collectors.joining(Pais.SEPARADOR)));
  }

  /**
   * Devuelve los países distintos de los autores.
   *
   * @param paisesAutores país de los autores
   * @return países, ordenados por nombre
   */
  static Set<String> paises(Collection<PaisAutor> paisesAutores) {
    return paisesAutores.stream()
        .flatMap(paisAutor -> Pais.separa(paisAutor.pais())
            .stream())
        .collect(Collectors.toCollection(TreeSet::new));
  }
}
