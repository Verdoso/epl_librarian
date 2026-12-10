package org.greeneyed.epl.librarian.services;

import static com.googlecode.cqengine.query.QueryFactory.and;
import static com.googlecode.cqengine.query.QueryFactory.ascending;
import static com.googlecode.cqengine.query.QueryFactory.contains;
import static com.googlecode.cqengine.query.QueryFactory.descending;
import static com.googlecode.cqengine.query.QueryFactory.equal;
import static com.googlecode.cqengine.query.QueryFactory.in;
import static com.googlecode.cqengine.query.QueryFactory.orderBy;
import static com.googlecode.cqengine.query.QueryFactory.queryOptions;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.ReadLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.WriteLock;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.greeneyed.epl.librarian.model.Autor;
import org.greeneyed.epl.librarian.model.DatosLibro;
import org.greeneyed.epl.librarian.model.Genero;
import org.greeneyed.epl.librarian.model.Idioma;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.greeneyed.epl.librarian.model.Pagina;
import org.greeneyed.epl.librarian.model.Pais;
import org.greeneyed.epl.librarian.model.PuedeSerFavorito;
import org.greeneyed.epl.librarian.model.Sumario;
import org.greeneyed.epl.librarian.services.CalibreService.TriFunction;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.greeneyed.epl.librarian.services.model.BusquedaElemento;
import org.greeneyed.epl.librarian.services.model.BusquedaLibro;
import org.greeneyed.epl.librarian.services.model.BusquedaLibroCalibre;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.googlecode.cqengine.ConcurrentIndexedCollection;
import com.googlecode.cqengine.IndexedCollection;
import com.googlecode.cqengine.attribute.SimpleAttribute;
import com.googlecode.cqengine.index.hash.HashIndex;
import com.googlecode.cqengine.index.suffix.SuffixTreeIndex;
import com.googlecode.cqengine.index.unique.UniqueIndex;
import com.googlecode.cqengine.query.Query;
import com.googlecode.cqengine.query.option.QueryOptions;
import com.googlecode.cqengine.resultset.ResultSet;

import jakarta.annotation.PostConstruct;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class BibliotecaService {
  private static final Predicate<? super Autor> AUTOR_INDETERMINADO = autor -> "AA. VV.".equals(autor.getNombre());

  public static interface ElementOrdering<T> {
    QueryOptions getQueryOptionsAscending();

    QueryOptions getQueryOptionsDescending();

    SimpleAttribute<T, String> getSortAttribute();
  }

  @Getter
  @AllArgsConstructor
  public enum IDIOMA_ORDERING implements ElementOrdering<Idioma> {
    POR_IDIOMA(queryOptions(orderBy(ascending(Idioma.IDIOMA_NOMBRE))), queryOptions(orderBy(descending(Idioma.IDIOMA_NOMBRE)))),
    POR_LIBROS(queryOptions(orderBy(ascending(Idioma.IDIOMA_LIBROS))), queryOptions(orderBy(descending(Idioma.IDIOMA_LIBROS)))),
    POR_LIBROS_CALIBRE(queryOptions(orderBy(ascending(Idioma.IDIOMA_LIBROS_CALIBRE), ascending(Idioma.IDIOMA_NOMBRE))),
        queryOptions(orderBy(descending(Idioma.IDIOMA_LIBROS_CALIBRE), ascending(Idioma.IDIOMA_NOMBRE))));

    private final QueryOptions queryOptionsAscending;
    private final QueryOptions queryOptionsDescending;
    private final SimpleAttribute<Idioma, String> sortAttribute = Idioma.IDIOMA_NOMBRE;

  }

  @Getter
  @AllArgsConstructor
  public enum GENERO_ORDERING implements ElementOrdering<Genero> {
    POR_GENERO(queryOptions(orderBy(ascending(Genero.GENERO_NOMBRE))), queryOptions(orderBy(descending(Genero.GENERO_NOMBRE)))),
    POR_LIBROS(queryOptions(orderBy(ascending(Genero.GENERO_LIBROS))), queryOptions(orderBy(descending(Genero.GENERO_LIBROS)))),
    POR_LIBROS_CALIBRE(queryOptions(orderBy(ascending(Genero.GENERO_LIBROS_CALIBRE), ascending(Genero.GENERO_NOMBRE))),
        queryOptions(orderBy(descending(Genero.GENERO_LIBROS_CALIBRE), ascending(Genero.GENERO_NOMBRE))));

    private final QueryOptions queryOptionsAscending;
    private final QueryOptions queryOptionsDescending;
    private final SimpleAttribute<Genero, String> sortAttribute = Genero.GENERO_NOMBRE;
  }

  @Getter
  @AllArgsConstructor
  public enum AUTOR_ORDERING implements ElementOrdering<Autor> {
    POR_AUTOR(queryOptions(orderBy(ascending(Autor.AUTOR_NOMBRE))), queryOptions(orderBy(descending(Autor.AUTOR_NOMBRE)))),
    POR_LIBROS(queryOptions(orderBy(ascending(Autor.AUTOR_LIBROS))), queryOptions(orderBy(descending(Autor.AUTOR_LIBROS)))),
    POR_LIBROS_CALIBRE(queryOptions(orderBy(ascending(Autor.AUTOR_LIBROS_CALIBRE), ascending(Autor.AUTOR_NOMBRE))),
        queryOptions(orderBy(descending(Autor.AUTOR_LIBROS_CALIBRE), ascending(Autor.AUTOR_NOMBRE)))),
    POR_PAIS(queryOptions(orderBy(ascending(Autor.AUTOR_PAIS), ascending(Autor.AUTOR_NOMBRE))),
        queryOptions(orderBy(descending(Autor.AUTOR_PAIS), ascending(Autor.AUTOR_NOMBRE))));

    private final QueryOptions queryOptionsAscending;
    private final QueryOptions queryOptionsDescending;
    private final SimpleAttribute<Autor, String> sortAttribute = Autor.AUTOR_NOMBRE;
  }

  @Getter
  @AllArgsConstructor
  public enum BOOK_ORDERING implements ElementOrdering<Libro> {
    POR_TITULO(queryOptions(orderBy(ascending(Libro.LIBRO_TITULO))), queryOptions(orderBy(descending(Libro.LIBRO_TITULO))))
    //
    , POR_PUBLICADO(queryOptions(orderBy(ascending(Libro.LIBRO_PUBLICADO), ascending(Libro.LIBRO_TITULO))),
        queryOptions(orderBy(descending(Libro.LIBRO_PUBLICADO), descending(Libro.LIBRO_TITULO))))
    //
    , POR_CALIBRE(queryOptions(orderBy(ascending(Libro.LIBRO_EN_CALIBRE), ascending(Libro.LIBRO_TITULO))),
        queryOptions(orderBy(descending(Libro.LIBRO_EN_CALIBRE), descending(Libro.LIBRO_TITULO))))
    //
    , POR_DESCARTE(queryOptions(orderBy(ascending(Libro.LIBRO_DESCARTADO), ascending(Libro.LIBRO_TITULO))),
        queryOptions(orderBy(descending(Libro.LIBRO_DESCARTADO), descending(Libro.LIBRO_TITULO))))
    //
    , POR_AUTOR(queryOptions(orderBy(ascending(Libro.LIBRO_AUTOR))), queryOptions(orderBy(descending(Libro.LIBRO_AUTOR))))
    //
    , POR_IDIOMA(queryOptions(orderBy(ascending(Libro.LIBRO_IDIOMA))), queryOptions(orderBy(descending(Libro.LIBRO_IDIOMA))))
    //
    , POR_COLECCION(queryOptions(orderBy(ascending(Libro.LIBRO_COLECCION), ascending(Libro.LIBRO_VOLUMEN), ascending(Libro.LIBRO_TITULO))),
        queryOptions(orderBy(descending(Libro.LIBRO_COLECCION), descending(Libro.LIBRO_VOLUMEN), descending(Libro.LIBRO_TITULO))))
    //
    ;

    private final QueryOptions queryOptionsAscending;
    private final QueryOptions queryOptionsDescending;
    private final SimpleAttribute<Libro, String> sortAttribute = Libro.LIBRO_TITULO;
  }

  @Value("${git.build.version}")
  private String buildVersion;

  private LocalDateTime fechaActualizacion = LocalDateTime.now();

  private final MapperService mapperService;
  private final PreferencesService preferencesService;
  private final CalibreService calibreService;
  private final VersionService versionService;
  private final DatosLibroService datosLibroService;
  private final ApplicationEventPublisher publicadorEventos;

  @Getter
  private final IndexedCollection<Libro> libreria = new ConcurrentIndexedCollection<>();
  @Getter
  private final IndexedCollection<Autor> autores = new ConcurrentIndexedCollection<>();
  @Getter
  private final IndexedCollection<Genero> generos = new ConcurrentIndexedCollection<>();
  @Getter
  private final IndexedCollection<Idioma> idiomas = new ConcurrentIndexedCollection<>();

  private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
  private final WriteLock writeLock = lock.writeLock();
  private final ReadLock readLock = lock.readLock();

  /** Continentes de cada país, por el nombre del país. */
  private volatile Map<String, List<String>> continentesPorPais = Map.of();

  private Sumario sumario = null;

  private List<LibroCalibre> librosCalibre = List.of();

  @PostConstruct
  public void postConstruct() {
    libreria.addIndex(UniqueIndex.onAttribute(Libro.LIBRO_ID));
    libreria.addIndex(SuffixTreeIndex.onAttribute(Libro.LIBRO_TITULO));
    libreria.addIndex(SuffixTreeIndex.onAttribute(Libro.LIBRO_TITULO_COMPARABLE));
    libreria.addIndex(SuffixTreeIndex.onAttribute(Libro.LIBRO_AUTOR));
    libreria.addIndex(SuffixTreeIndex.onAttribute(Libro.LIBRO_IDIOMA));
    libreria.addIndex(HashIndex.onAttribute(Libro.LIBRO_PUBLICADO));
    libreria.addIndex(HashIndex.onAttribute(Libro.LIBRO_AUTORES));
    libreria.addIndex(HashIndex.onAttribute(Libro.LIBRO_GENEROS));
    libreria.addIndex(SuffixTreeIndex.onAttribute(Libro.LIBRO_COLECCION));
    libreria.addIndex(SuffixTreeIndex.onAttribute(Libro.LIBRO_GENEROS));
    libreria.addIndex(HashIndex.onAttribute(Libro.LIBRO_EN_CALIBRE));
    //
    autores.addIndex(UniqueIndex.onAttribute(Autor.AUTOR_ID));
    autores.addIndex(SuffixTreeIndex.onAttribute(Autor.AUTOR_NOMBRE));
    autores.addIndex(HashIndex.onAttribute(Autor.AUTOR_FAVORITO));
    //
    generos.addIndex(UniqueIndex.onAttribute(Genero.GENERO_ID));
    generos.addIndex(SuffixTreeIndex.onAttribute(Genero.GENERO_NOMBRE));
    generos.addIndex(HashIndex.onAttribute(Genero.GENERO_FAVORITO));
    //
    idiomas.addIndex(UniqueIndex.onAttribute(Idioma.IDIOMA_ID));
    idiomas.addIndex(SuffixTreeIndex.onAttribute(Idioma.IDIOMA_NOMBRE));
    idiomas.addIndex(HashIndex.onAttribute(Idioma.IDIOMA_FAVORITO));
    //
    log.info("Inicializando versi\u00f3n: {}", buildVersion);
  }

  public void update(UpdateSpec updateSpec) {
    writeLock.lock();
    try {
      // Limpiamos y añadimos los elementos individuales para que no haya referencias
      // sueltas
      libreria.clear();
      final List<Libro> libros = updateSpec.getLibroCSVs()
          .stream()
          .map(mapperService::from)
          .collect(Collectors.toList());
      libreria.addAll(libros);
      log.info("Libros a\u00f1adidos.");
      updateCalibre(false);
      //
      actualizaDescartadosOcultos(preferencesService.getDescartadosOcultos());
      //
      this.fechaActualizacion = updateSpec.getFechaActualizacion();
      if (this.fechaActualizacion == null) {
        this.fechaActualizacion = LocalDateTime.now();
      }
      log.info("Libros almacenados en la biblioteca: {}", libreria.size());
      //
      // Inicializamos el sumario
      sumario = null;
    } catch (Exception e) {
      log.error("Error reconstruyendo biblioteca", e);
    } finally {
      writeLock.unlock();
    }
  }

  public Sumario getSumario() {
    // La versión se comprueba en segundo plano: si llega después de calcular el
    // sumario, hay que recalcularlo
    if (sumario == null || (sumario.getLatestVersion() == null && versionService.getLatestVersion() != null)) {
      sumario = Sumario.builder()
          .buildVersion(buildVersion)
          .latestVersion(versionService.getLatestVersion())
          .fechaActualizacion(fechaActualizacion.atZone(ZoneId.systemDefault())
              .toInstant()
              .toEpochMilli())
          .libros(libreria.size())
          .autores((int) autores.stream()
              .filter(Autor::tieneLibros)
              .count())
          .autoresConPais((int) autores.stream()
              .filter(Autor::tieneLibros)
              .filter(autor -> autor.getPais() != null)
              .count())
          .generos((int) generos.stream()
              .filter(Genero::tieneLibros)
              .count())
          .idiomas((int) idiomas.stream()
              .filter(Idioma::tieneLibros)
              .count())
          .miniaturasEnTabla(preferencesService.thumbnailsInMain())
          .integracionCalibreHabilitada(calibreService.isEnabled())
          .recargaEPLHabilitada(isEplReloadEnabled())
          .build();
    }
    return sumario;
  }

  public boolean isEplReloadEnabled() {
    return preferencesService.eplReloadEnabled();
  }

  public Pagina<Libro> paginaLibros(BusquedaLibro busquedaLibro) {
    Pagina<Libro> pagina = new Pagina<>();
    preferencesService.actualizarAutoresPreferidosMarcado(busquedaLibro.isSoloAutoresFavoritos());
    preferencesService.actualizarGenerosPreferidosMarcado(busquedaLibro.isSoloGenerosFavoritos());
    preferencesService.actualizarIdiomasPreferidosMarcado(busquedaLibro.isSoloIdiomasFavoritos());
    preferencesService.actualizarDescartadosOcultosMarcado(busquedaLibro.getOcultarDescartados());
    preferencesService.actualizarSoloNoEnPropiedadMarcado(busquedaLibro.getSoloNoEnPropiedad());
    readLock.lock();
    try (final ResultSet<Libro> queryResult = libreria.retrieve(busquedaLibro.getQuery(preferencesService), busquedaLibro.getQueryOptions())) {
      pagina.setTotal(queryResult.size());
      pagina.setResults(queryResult.stream()
          .skip((busquedaLibro.getNumeroPagina() - 1) * (long) busquedaLibro.getPorPagina())
          .limit(busquedaLibro.getPorPagina())
          .toList());
    } finally {
      readLock.unlock();
    }
    return pagina;
  }

  /**
   * Devuelve una página de los libros de la biblioteca de Calibre, estén o no en
   * la biblioteca de EPL, con los datos propios guardados de cada uno.
   *
   * @param busqueda criterios de filtrado, ordenación y paginación
   * @return página con los libros de Calibre que cumplen los criterios
   */
  public Pagina<LibroCalibre> paginaLibrosCalibre(BusquedaLibroCalibre busqueda) {
    List<LibroCalibre> filtrados;
    readLock.lock();
    try {
      filtrados = librosCalibre.stream()
          .filter(busqueda.getFiltro(preferencesService.getAutoresPreferidos(), preferencesService.getIdiomasPreferidos(),
              preferencesService.getGenerosPreferidos()))
          .toList();
    } finally {
      readLock.unlock();
    }
    // Para filtrar u ordenar por datos propios, todos los libros han de llevarlos;
    // si no, basta con añadirlos a los de la página
    boolean conTodosLosDatos = busqueda.requiereDatosPropios();
    if (conTodosLosDatos) {
      filtrados = conDatosPropios(filtrados, datosLibroService.obtenerTodos()).stream()
          .filter(busqueda.getFiltroDatosPropios())
          .toList();
    }
    List<LibroCalibre> pagina = filtrados.stream()
        .sorted(busqueda.getComparador())
        .skip((busqueda.getNumeroPagina() - 1) * (long) busqueda.getPorPagina())
        .limit(busqueda.getPorPagina())
        .toList();
    return new Pagina<>(conTodosLosDatos ? pagina : conDatosPropios(pagina), filtrados.size());
  }

  private List<LibroCalibre> conDatosPropios(List<LibroCalibre> libros) {
    return conDatosPropios(libros, datosLibroService.obtener(libros.stream()
        .map(LibroCalibre::getUuid)
        .filter(Objects::nonNull)
        .toList()));
  }

  private static List<LibroCalibre> conDatosPropios(List<LibroCalibre> libros,
      Map<String, DatosLibro> datos) {
    return libros.stream()
        .map(libro -> libro.withDatosPropios(libro.getUuid() == null ? null : datos.get(libro.getUuid())))
        .toList();
  }

  /**
   * Guarda los datos propios (puntuación y notas) de un libro de Calibre.
   *
   * @param uuid  identificador (uuid de Calibre) del libro
   * @param datos puntuación y notas; una puntuación 0 la quita
   * @return datos guardados, o nulo si ya no queda ninguno
   * @throws NoSuchElementException   si no hay ningún libro de Calibre con ese
   *                                  uuid
   * @throws IllegalArgumentException si los datos no son válidos
   */
  public DatosLibro guardaDatosLibroCalibre(String uuid,
      DatosLibro datos) {
    LibroCalibre libro = buscaLibroCalibre(uuid);
    Integer idEpl = libro.getIdsEpl()
        .size() == 1 ? libro.getIdsEpl()
            .get(0) : null;
    return datosLibroService.guardar(uuid, idEpl, datos);
  }

  private LibroCalibre buscaLibroCalibre(String uuid) {
    readLock.lock();
    try {
      return librosCalibre.stream()
          .filter(libro -> uuid.equals(libro.getUuid()))
          .findFirst()
          .orElseThrow(() -> new NoSuchElementException("No hay ningún libro de Calibre con uuid " + uuid));
    } finally {
      readLock.unlock();
    }
  }

  public Pagina<Autor> paginaAutor(BusquedaElemento<Autor> busquedaAutor) {
    return paginaElementos(autores, busquedaAutor);
  }

  public Pagina<Genero> paginaGenero(BusquedaElemento<Genero> busquedaGenero) {
    return paginaElementos(generos, busquedaGenero);
  }

  public Pagina<Idioma> paginaIdioma(BusquedaElemento<Idioma> busquedaIdioma) {
    return paginaElementos(idiomas, busquedaIdioma);
  }

  private <O extends PuedeSerFavorito> Pagina<O> paginaElementos(IndexedCollection<O> elementos,
      BusquedaElemento<O> busqueda) {
    Pagina<O> pagina = new Pagina<>();
    readLock.lock();
    try (final ResultSet<O> queryResult = elementos.retrieve(busqueda.getQuery(), busqueda.getQueryOptions())) {
      Predicate<O> filtroFavoritos = element -> !busqueda.isSoloFavoritos() || Boolean.TRUE.equals(element.getFavorito());
      pagina.setTotal((int) queryResult.stream()
          .filter(filtroFavoritos)
          .count());
      pagina.setResults(queryResult.stream()
          .filter(filtroFavoritos)
          .skip((busqueda.getNumeroPagina() - 1) * (long) busqueda.getPorPagina())
          .limit(busqueda.getPorPagina())
          .toList());
    } finally {
      readLock.unlock();
    }
    return pagina;
  }

  public void setDescarte(Integer libroId,
      boolean descartado) {
    log.info("Actualizando libros descarte...");
    writeLock.lock();
    try {
      try (final ResultSet<Libro> queryResult = libreria.retrieve(in(Libro.LIBRO_ID, libroId))) {
        queryResult.stream()
            .forEach(libro -> {
              libreria.remove(libro);
              libro.setDescartado(descartado);
              libreria.add(libro);
            });
      }
    } finally {
      writeLock.unlock();
    }
    log.info("...actualizado");
  }

  public void actualizaDescartadosOcultos(Set<Integer> libros) {
    log.info("Actualizando libros descartados...");
    writeLock.lock();
    try {
      libreria.stream()
          .filter(libro -> libros.contains(libro.getId()))
          .toList()
          .forEach(libro -> {
            libreria.remove(libro);
            libro.setDescartado(true);
            libreria.add(libro);
          });
    } finally {
      writeLock.unlock();
    }
    log.info("...actualizados");
  }

  /**
   * Sincroniza el estado de favorito de los autores con el conjunto indicado:
   * marca los que están y desmarca los que no.
   *
   * @param autoresFavoritos nombres de los autores favoritos
   */
  public void actualizaAutoresPreferidos(Set<String> autoresFavoritos) {
    actualizaFavoritos(autores, autoresFavoritos);
  }

  /**
   * Sincroniza el estado de favorito de los idiomas con el conjunto indicado:
   * marca los que están y desmarca los que no.
   *
   * @param idiomasFavoritos nombres de los idiomas favoritos
   */
  public void actualizaIdiomasFavoritos(Set<String> idiomasFavoritos) {
    actualizaFavoritos(idiomas, idiomasFavoritos);
  }

  /**
   * Sincroniza el estado de favorito de los géneros con el conjunto indicado:
   * marca los que están y desmarca los que no.
   *
   * @param generosFavoritos nombres de los géneros favoritos
   */
  public void actualizaGenerosFavoritos(Set<String> generosFavoritos) {
    actualizaFavoritos(generos, generosFavoritos);
  }

  private <O extends PuedeSerFavorito> void actualizaFavoritos(IndexedCollection<O> elementos,
      Set<String> favoritos) {
    writeLock.lock();
    try {
      List<O> cambiados = elementos.stream()
          .filter(element -> favoritos.contains(element.getNombre()) != Boolean.TRUE.equals(element.getFavorito()))
          .toList();
      cambiados.forEach(element -> {
        elementos.remove(element);
        element.setFavorito(favoritos.contains(element.getNombre()));
        elementos.add(element);
      });
      log.info("Actualizados {} elementos favoritos", cambiados.size());
    } finally {
      writeLock.unlock();
    }
  }

  private TriFunction<String, String, CalibreService.CALIBRE_LANGUAGE, List<Integer>> SEARCH_AND_UDPATE_BOOK = (titulo,
      autores,
      calibreLanguage) -> {
    List<Libro> aModificar = new ArrayList<>();
    List<Integer> ids = null;
    Set<String> autoresSet = Arrays.asList(autores.split(" & "))
        .stream()
        .map(Autor::getNombreComparable)
        .collect(Collectors.toSet());
    Query<Libro> query = equal(Libro.LIBRO_TITULO_COMPARABLE, Libro.tituloComparable(titulo));
    if (calibreLanguage != null) {
      query = and(query, equal(Libro.LIBRO_IDIOMA, calibreLanguage.getEplLabel()));
    }
    try (ResultSet<Libro> queryResult = libreria.retrieve(query)) {
      queryResult.stream()
          .forEach(libro -> {
            Set<String> autoresSetLibro = libro.getListaAutores()
                .stream()
                .map(Autor::getNombreComparable)
                .collect(Collectors.toSet());
            if (autoresSetLibro.containsAll(autoresSet) && autoresSet.containsAll(autoresSetLibro)) {
              aModificar.add(libro);
            }
          });
    }
    if (!aModificar.isEmpty()) {
      ids = aModificar.stream()
          .map(Libro::getId)
          .toList();
    }
    return ids;
  };

  public Pagina<Autor> getTopAutores(int porPagina) {
    List<Autor> topAutores = autores.stream()
        .filter(AUTOR_INDETERMINADO.negate())
        .map(autor -> {
          try (ResultSet<Libro> queryResult = libreria
              .retrieve(and(in(Libro.LIBRO_AUTORES, Libro.flattenToAscii(autor.getNombre())), equal(Libro.LIBRO_EN_CALIBRE, Boolean.TRUE)))) {
            return new Autor(autor.getNombre(), queryResult.size());
          }
        })
        .sorted(Comparator.comparing(Autor::getLibros)
            .thenComparing(Autor::getNombre)
            .reversed())
        .filter(Autor::tieneLibros)
        .limit(porPagina)
        .toList();
    return new Pagina<Autor>(topAutores, topAutores.size());
  }

  /**
   * Devuelve los países con más libros, contando cada libro una vez en cada país
   * de sus autores. Los libros sin ningún autor con país no se cuentan.
   *
   * @param porPagina     número máximo de países
   * @param soloEnCalibre si solo se cuentan los libros que están en Calibre
   * @return países ordenados de más a menos libros
   */
  public Pagina<Pais> getPaises(int porPagina,
      boolean soloEnCalibre) {
    return cuentaLibrosPorPais(List::of, porPagina, soloEnCalibre);
  }

  /**
   * Devuelve los continentes con más libros, contando cada libro una vez en cada
   * continente de los países de sus autores. Los libros sin ningún autor de un
   * país con continente conocido no se cuentan.
   *
   * @param porPagina     número máximo de continentes
   * @param soloEnCalibre si solo se cuentan los libros que están en Calibre
   * @return continentes ordenados de más a menos libros
   */
  public Pagina<Pais> getContinentes(int porPagina,
      boolean soloEnCalibre) {
    Map<String, List<String>> continentes = continentesPorPais;
    return cuentaLibrosPorPais(pais -> continentes.getOrDefault(pais, List.of()), porPagina, soloEnCalibre);
  }

  /**
   * Cuenta los libros de cada grupo de países, contando cada libro una vez en
   * cada grupo de los países de sus autores.
   *
   * @param grupos        grupos a los que pertenece cada país
   * @param porPagina     número máximo de grupos
   * @param soloEnCalibre si solo se cuentan los libros que están en Calibre
   * @return grupos ordenados de más a menos libros
   */
  private Pagina<Pais> cuentaLibrosPorPais(Function<String, List<String>> grupos,
      int porPagina,
      boolean soloEnCalibre) {
    readLock.lock();
    try {
      Map<String, List<String>> gruposPorAutor = autores.stream()
          .filter(autor -> autor.getPais() != null)
          .collect(Collectors.toMap(Autor::getNombre, autor -> Pais.separa(autor.getPais())
              .stream()
              .flatMap(pais -> grupos.apply(pais)
                  .stream())
              .toList()));
      Map<String, Integer> librosPorGrupo = new HashMap<>();
      libreria.stream()
          .filter(libro -> !soloEnCalibre || Boolean.TRUE.equals(libro.getInCalibre()))
          .map(libro -> libro.getListaAutores()
              .stream()
              .map(String::trim)
              .flatMap(autor -> gruposPorAutor.getOrDefault(autor, List.of())
                  .stream())
              .collect(Collectors.toSet()))
          .forEach(gruposLibro -> gruposLibro.forEach(grupo -> librosPorGrupo.merge(grupo, 1, Integer::sum)));
      List<Pais> resultado = librosPorGrupo.entrySet()
          .stream()
          .map(entrada -> new Pais(entrada.getKey(), entrada.getValue()))
          .sorted(Comparator.comparing(Pais::libros)
              .reversed()
              .thenComparing(Pais::nombre))
          .limit(porPagina)
          .toList();
      return new Pagina<>(resultado, resultado.size());
    } finally {
      readLock.unlock();
    }
  }

  /**
   * Sustituye los continentes de los países, que se usan para contar los libros
   * por continente.
   *
   * @param continentes continentes de cada país, por el nombre del país
   */
  public void asignaContinentesPaises(Map<String, List<String>> continentes) {
    continentesPorPais = Map.copyOf(continentes);
  }

  /**
   * Asigna el país a los autores indicados; los que no están en la biblioteca se
   * ignoran.
   *
   * @param paisPorAutor país de cada autor, por nombre; un país nulo lo quita
   */
  public void asignaPaisesAutores(Map<String, String> paisPorAutor) {
    if (paisPorAutor.isEmpty()) {
      return;
    }
    writeLock.lock();
    try {
      List<Autor> cambiados = autores.stream()
          .filter(autor -> paisPorAutor.containsKey(autor.getNombre()))
          .filter(autor -> !Objects.equals(paisPorAutor.get(autor.getNombre()), autor.getPais()))
          .toList();
      cambiados.forEach(autor -> {
        autores.remove(autor);
        autor.setPais(paisPorAutor.get(autor.getNombre()));
        autores.add(autor);
      });
      if (!cambiados.isEmpty()) {
        sumario = null;
      }
    } finally {
      writeLock.unlock();
    }
  }

  /**
   * Devuelve los nombres de los autores por orden de prioridad para buscar su
   * país: primero los que tienen libros en Calibre o son favoritos, y después el
   * resto, de más a menos libros. No incluye los autores indeterminados (AA.
   * VV.).
   *
   * @return nombres de los autores
   */
  public List<String> nombresAutoresPorPrioridad() {
    readLock.lock();
    try {
      return autores.stream()
          .filter(AUTOR_INDETERMINADO.negate())
          .sorted(Comparator.comparing((Autor autor) -> autor.getLibrosCalibre() > 0 || Boolean.TRUE.equals(autor.getFavorito()))
              .thenComparing(Autor::getLibros)
              .reversed()
              .thenComparing(Autor::getNombre))
          .map(Autor::getNombre)
          .toList();
    } finally {
      readLock.unlock();
    }
  }

  /**
   * Indica si hay un autor con ese nombre exacto en la biblioteca o en Calibre.
   *
   * @param nombre nombre del autor
   * @return cierto si el autor existe
   */
  public boolean existeAutor(String nombre) {
    readLock.lock();
    try (ResultSet<Autor> resultado = autores.retrieve(equal(Autor.AUTOR_ID, nombre))) {
      return resultado.isNotEmpty();
    } finally {
      readLock.unlock();
    }
  }

  public Pagina<Idioma> getTopIdiomas(int porPagina) {
    List<Idioma> topIdiomas = idiomas.stream()
        .map(idioma -> {
          try (final ResultSet<Libro> queryResult = libreria
              .retrieve(and(equal(Libro.LIBRO_IDIOMA, Libro.flattenToAscii(idioma.getNombre())), equal(Libro.LIBRO_EN_CALIBRE, Boolean.TRUE)))) {
            return new Idioma(idioma.getNombre(), queryResult.size());
          }
        })
        .sorted(Comparator.comparing(Idioma::getLibros)
            .thenComparing(Idioma::getNombre)
            .reversed())
        .filter(Idioma::tieneLibros)
        .limit(porPagina)
        .toList();
    return new Pagina<Idioma>(topIdiomas, topIdiomas.size());
  }

  public Pagina<Genero> getTopGeneros(int porPagina) {
    List<Genero> topGeneros = generos.stream()
        .map(genero -> {
          try (final ResultSet<Libro> queryResult = libreria
              .retrieve(and(in(Libro.LIBRO_GENEROS, Libro.flattenToAscii(genero.getNombre())), equal(Libro.LIBRO_EN_CALIBRE, Boolean.TRUE)))) {
            return new Genero(genero.getNombre(), queryResult.size());
          }
        })
        .sorted(Comparator.comparing(Genero::getLibros)
            .thenComparing(Genero::getNombre)
            .reversed())
        .filter(Genero::tieneLibros)
        .limit(porPagina)
        .toList();
    return new Pagina<Genero>(topGeneros, topGeneros.size());
  }

  public void updateCalibre(boolean withReset) {
    writeLock.lock();
    try {
      // Actualizamos segun los datos que tenemos
      log.info("Recopilando libros de Calibre...");
      List<LibroCalibre> leidosDeCalibre = calibreService.updateLibros(SEARCH_AND_UDPATE_BOOK);
      Set<Integer> enCalibre = leidosDeCalibre.stream()
          .flatMap(libro -> libro.getIdsEpl()
              .stream())
          .collect(Collectors.toSet());
      librosCalibre = marcaEnBiblioteca(leidosDeCalibre);
      List<Libro> librosYaNoEnCablibre = libreria.stream()
          .filter(Libro::getInCalibre)
          .filter(libro -> !enCalibre.contains(libro.getId()))
          .toList();
      List<Libro> librosEnCablibre = libreria.stream()
          .filter(libro -> enCalibre.contains(libro.getId()))
          .toList();
      log.debug("Actualizando libros que tenemos...");
      libreria.removeAll(librosEnCablibre);
      librosEnCablibre.forEach(libro -> libro.setInCalibre(Boolean.TRUE));
      libreria.addAll(librosEnCablibre);
      log.debug("Actualizados {} libros que tenemos en Calibre.", librosEnCablibre.size());
      log.debug("Actualizando libros que ya no tenemos...");
      libreria.removeAll(librosYaNoEnCablibre);
      librosYaNoEnCablibre.forEach(libro -> libro.setInCalibre(Boolean.FALSE));
      libreria.addAll(librosYaNoEnCablibre);
      log.debug("Actualizados {} libros que ya no tenemos en Calibre.", librosYaNoEnCablibre.size());
      log.info("Recopilados {} libros de Calibre", enCalibre.size());
      recopilaAutores();
      actualizaAutoresPreferidos(preferencesService.getAutoresPreferidos());
      publicadorEventos.publishEvent(new AutoresRecopiladosEvent());
      recopilaIdiomas();
      actualizaIdiomasFavoritos(preferencesService.getIdiomasPreferidos());
      recopilaGeneros();
      actualizaGenerosFavoritos(preferencesService.getGenerosPreferidos());
      sumario = null;
    } finally {
      writeLock.unlock();
    }
  }

  /**
   * Crea un elemento agregado (autor, idioma, género) con su número de libros.
   */
  @FunctionalInterface
  private interface CreadorElemento<E> {
    E crea(String nombre,
        int libros,
        int librosCalibre);
  }

  /**
   * Número de libros de Calibre por nombre normalizado, con el primer nombre
   * original encontrado para cada uno.
   */
  private record RecuentoCalibre(Map<String, Integer> libros, Map<String, String> nombres) {
    int librosDe(String normalizado) {
      return libros.getOrDefault(normalizado, 0);
    }
  }

  private void recopilaAutores() {
    recopila("autores", autores, libreria.stream()
        .flatMap(libro -> libro.getListaAutores()
            .stream()),
        LibroCalibre::getListaAutores, Autor::getNombreComparable, nombre -> cuentaLibrosEpl(in(Libro.LIBRO_AUTORES, Libro.flattenToAscii(nombre))),
        Autor::new);
  }

  private void recopilaIdiomas() {
    recopila("idiomas", idiomas, libreria.stream()
        .map(Libro::getIdioma),
        libro -> StringUtils.isBlank(libro.getIdioma()) ? List.of()
            : List.of(libro.getIdioma()
                .trim()),
        Libro::flattenToAscii, nombre -> cuentaLibrosEpl(contains(Libro.LIBRO_IDIOMA, Libro.flattenToAscii(nombre))), Idioma::new);
  }

  private void recopilaGeneros() {
    recopila("géneros", generos, libreria.stream()
        .flatMap(libro -> libro.getListaGeneros()
            .stream()),
        LibroCalibre::getListaGeneros, Libro::flattenToAscii, nombre -> cuentaLibrosEpl(in(Libro.LIBRO_GENEROS, Libro.flattenToAscii(nombre))),
        Genero::new);
  }

  /**
   * Reconstruye una colección de elementos con los de la biblioteca de EPL y los
   * de Calibre, para poder marcar como favoritos también los que solo están en
   * Calibre. Los de Calibre que coinciden con uno de EPL, una vez normalizados,
   * se cuentan en él; el resto se añaden con su nombre de Calibre.
   *
   * @param descripcion    nombre de los elementos, para las trazas
   * @param coleccion      colección a reconstruir
   * @param nombresEpl     nombres de los elementos en los libros de EPL, con
   *                       repeticiones
   * @param nombresCalibre nombres de los elementos de cada libro de Calibre
   * @param normalizacion  normalización con la que se comparan los nombres
   * @param librosEpl      número de libros de EPL de un elemento
   * @param creador        constructor de los elementos
   */
  private <E extends PuedeSerFavorito> void recopila(String descripcion,
      IndexedCollection<E> coleccion,
      Stream<String> nombresEpl,
      Function<LibroCalibre, List<String>> nombresCalibre,
      UnaryOperator<String> normalizacion,
      ToIntFunction<String> librosEpl,
      CreadorElemento<E> creador) {
    log.info("Recopilando {}...", descripcion);
    RecuentoCalibre recuento = cuentaLibrosCalibre(nombresCalibre, normalizacion);
    List<E> deEpl = nombresEpl.filter(StringUtils::isNotBlank)
        .map(String::trim)
        .distinct()
        .map(nombre -> creador.crea(nombre, librosEpl.applyAsInt(nombre), recuento.librosDe(normalizacion.apply(nombre))))
        .toList();
    Set<String> normalizadosEpl = deEpl.stream()
        .map(elemento -> normalizacion.apply(elemento.getNombre()))
        .collect(Collectors.toSet());
    coleccion.clear();
    coleccion.addAll(deEpl);
    recuento.nombres()
        .forEach((normalizado,
            nombre) -> {
          if (!normalizadosEpl.contains(normalizado)) {
            coleccion.add(creador.crea(nombre, 0, recuento.librosDe(normalizado)));
          }
        });
    log.info("Recopilados {} {}", coleccion.size(), descripcion);
  }

  /**
   * Cuenta en cuántos libros de Calibre aparece cada elemento; si un libro lo
   * repite con variantes del nombre, cuenta una sola vez.
   */
  private RecuentoCalibre cuentaLibrosCalibre(Function<LibroCalibre, List<String>> nombresCalibre,
      UnaryOperator<String> normalizacion) {
    Map<String, Integer> libros = new HashMap<>();
    Map<String, String> nombres = new LinkedHashMap<>();
    librosCalibre.forEach(libro -> nombresCalibre.apply(libro)
        .stream()
        .collect(Collectors.toMap(normalizacion, nombre -> nombre, (primero,
            segundo) -> primero, LinkedHashMap::new))
        .forEach((normalizado,
            nombre) -> {
          libros.merge(normalizado, 1, Integer::sum);
          nombres.putIfAbsent(normalizado, nombre);
        }));
    return new RecuentoCalibre(libros, nombres);
  }

  private int cuentaLibrosEpl(Query<Libro> consulta) {
    try (final ResultSet<Libro> queryResult = libreria.retrieve(consulta)) {
      return queryResult.size();
    }
  }

  private List<LibroCalibre> marcaEnBiblioteca(List<LibroCalibre> leidosDeCalibre) {
    return leidosDeCalibre.stream()
        .map(libro -> libro.withEnBiblioteca(libro.getIdsEpl()
            .stream()
            .anyMatch(this::estaEnBiblioteca)))
        .toList();
  }

  private boolean estaEnBiblioteca(Integer idEpl) {
    try (ResultSet<Libro> queryResult = libreria.retrieve(equal(Libro.LIBRO_ID, idEpl))) {
      return queryResult.isNotEmpty();
    }
  }
}
