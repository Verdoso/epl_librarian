package org.greeneyed.epl.librarian.services;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.LimiteExcedido;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.ResultadoPais;
import org.greeneyed.epl.librarian.services.PaisesAutoresRepositorio.ErrorPaisesAutores;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

/**
 * Mantiene el país de los autores: lo asigna desde la lista inicial distribuida
 * con la aplicación ({@link SemillaPaisesAutores}) y desde la base de datos de
 * la aplicación cada vez que se recopilan los autores, busca en Wikidata en
 * segundo plano el de los autores nuevos y permite fijarlo a mano. Después de
 * cada búsqueda, busca los continentes de los países nuevos
 * ({@link ContinentesService}). En desarrollo, los países fijados a mano se
 * llevan también a la lista inicial ({@link CorreccionesPaisesAutores}).
 * <p>
 * La búsqueda recorre todo el catálogo por lotes y guarda cada lote al
 * acabarlo, de manera que si se interrumpe sigue por donde iba la próxima vez.
 * Los autores no encontrados o ambiguos se vuelven a buscar pasado un tiempo.
 * Se desactiva con la propiedad {@code buscar_paises_autores=false}.
 */
@Service
@Slf4j
public class PaisAutorService {

  static final int TAMANO_LOTE = 40;
  static final Duration REINTENTO_NO_ENCONTRADOS = Duration.ofDays(90);
  static final int LONGITUD_MAXIMA_PAIS = 100;

  private static final int MAXIMO_INTENTOS_POR_LOTE = 3;
  private static final Duration ESPERA_MAXIMA_POR_LIMITE = Duration.ofMinutes(5);

  private final BibliotecaService bibliotecaService;
  private final PaisesAutoresRepositorio repositorio;
  private final ConsultaWikidata consultaWikidata;
  private final SemillaPaisesAutores semilla;
  private final ContinentesService continentesService;
  private final CorreccionesPaisesAutores correcciones;
  private final boolean busquedaHabilitada;

  private final ExecutorService ejecutor = Executors.newSingleThreadExecutor(tarea -> {
    Thread hilo = new Thread(tarea, "busqueda-paises-autores");
    hilo.setDaemon(true);
    return hilo;
  });
  private final AtomicBoolean busquedaEnCurso = new AtomicBoolean(false);
  private final AtomicBoolean busquedaRepetida = new AtomicBoolean(false);

  /** Pausa entre lotes, para no saturar Wikidata. */
  Duration pausaEntreLotes = Duration.ofSeconds(1);

  /**
   * Crea el servicio.
   *
   * @param bibliotecaService  biblioteca con los autores
   * @param repositorio        países guardados de los autores
   * @param consultaWikidata   consulta del país de los autores en Wikidata
   * @param semilla            lista inicial de países distribuida con la
   *                           aplicación
   * @param continentesService continentes de los países de los autores
   * @param correcciones       registro en desarrollo de los países fijados a mano
   *                           en la lista inicial
   * @param busquedaHabilitada si se busca en Wikidata el país de los autores que
   *                           no lo tienen
   */
  @Autowired
  public PaisAutorService(BibliotecaService bibliotecaService, PaisesAutoresRepositorio repositorio, ConsultaWikidata consultaWikidata,
      SemillaPaisesAutores semilla, ContinentesService continentesService, CorreccionesPaisesAutores correcciones,
      @Value("${buscar_paises_autores:true}") boolean busquedaHabilitada) {
    this.bibliotecaService = bibliotecaService;
    this.repositorio = repositorio;
    this.consultaWikidata = consultaWikidata;
    this.semilla = semilla;
    this.continentesService = continentesService;
    this.correcciones = correcciones;
    this.busquedaHabilitada = busquedaHabilitada;
  }

  /**
   * Asigna a los autores recién recopilados el país de la lista inicial y el
   * guardado, y los continentes conocidos de los países, y, si está habilitada,
   * lanza la búsqueda de los que no están en ninguno de los dos.
   *
   * @param evento aviso de que se han recopilado los autores
   */
  @EventListener
  public void alRecopilarAutores(AutoresRecopiladosEvent evento) {
    bibliotecaService.asignaPaisesAutores(paisesConocidos(semilla.entradas(), repositorio.leeTodos()));
    continentesService.asignaConocidos();
    if (busquedaHabilitada) {
      lanzaBusqueda();
    } else {
      log.debug("Búsqueda del país de los autores deshabilitada");
    }
  }

  /**
   * Fija a mano el país de un autor; la búsqueda automática no lo vuelve a
   * cambiar. Un país vacío borra el fijado a mano: el autor vuelve a tener el de
   * la lista inicial o, si no está en ella, se vuelve a buscar.
   *
   * @param nombre nombre exacto del autor
   * @param pais   país o países separados por comas, o vacío para volver al país
   *               automático
   * @return país que queda asignado al autor, o nulo si no tiene
   * @throws NoSuchElementException   si no hay ningún autor con ese nombre
   * @throws IllegalArgumentException si el país es demasiado largo
   * @throws ErrorPaisesAutores       si no se puede guardar
   */
  public String fijaPaisManual(String nombre,
      String pais) {
    if (nombre == null || !bibliotecaService.existeAutor(nombre)) {
      throw new NoSuchElementException("No hay ningún autor con el nombre " + nombre);
    }
    String manual = normalizaPais(pais);
    String asignado = manual;
    if (manual == null) {
      repositorio.borra(nombre);
      PaisAutor deSemilla = semilla.entradas()
          .get(nombre);
      asignado = deSemilla == null ? null : deSemilla.pais();
      log.info("Borrado el país fijado a mano del autor {}", nombre);
    } else {
      repositorio.guardaManual(new PaisAutor(nombre, null, manual, EstadoPaisAutor.MANUAL, LocalDateTime.now()));
      log.info("Fijado a mano el país del autor {}: {}", nombre, manual);
    }
    correcciones.registra(nombre, manual);
    Map<String, String> asignacion = new HashMap<>();
    asignacion.put(nombre, asignado);
    bibliotecaService.asignaPaisesAutores(asignacion);
    return asignado;
  }

  /**
   * Limpia el país escrito por el usuario: quita los caracteres de control y los
   * espacios sobrantes.
   *
   * @param pais país escrito por el usuario
   * @return país limpio, o nulo si queda vacío
   * @throws IllegalArgumentException si supera la longitud máxima
   */
  static String normalizaPais(String pais) {
    if (pais == null) {
      return null;
    }
    String limpio = pais.replaceAll("\\p{Cntrl}", " ")
        .replaceAll("\\s+", " ")
        .strip();
    if (limpio.length() > LONGITUD_MAXIMA_PAIS) {
      throw new IllegalArgumentException("El país no puede superar los " + LONGITUD_MAXIMA_PAIS + " caracteres");
    }
    return limpio.isEmpty() ? null : limpio;
  }

  /**
   * Indica si hay que buscar el país de un autor. Los autores de la lista inicial
   * no se buscan nunca: la lista se actualiza con cada versión.
   *
   * @param guardado  país guardado del autor, o nulo si no hay
   * @param enSemilla si el autor está en la lista inicial
   * @param ahora     momento actual
   * @return cierto si no está en la lista inicial y no se ha buscado nunca, o no
   *         se encontró hace tiempo
   */
  static boolean necesitaBusqueda(PaisAutor guardado,
      boolean enSemilla,
      LocalDateTime ahora) {
    if (enSemilla) {
      return false;
    }
    return guardado == null || (guardado.estado()
        .esReintentable()
        && guardado.actualizado()
            .isBefore(ahora.minus(REINTENTO_NO_ENCONTRADOS)));
  }

  /**
   * Junta los países conocidos de la lista inicial y los guardados; los guardados
   * (encontrados por el usuario o fijados a mano) tienen prioridad.
   */
  private static Map<String, String> paisesConocidos(Map<String, PaisAutor> deSemilla,
      Map<String, PaisAutor> guardados) {
    Map<String, String> paises = new HashMap<>();
    Stream.concat(deSemilla.values()
        .stream(),
        guardados.values()
            .stream())
        .filter(paisAutor -> paisAutor.pais() != null)
        .forEach(paisAutor -> paises.put(paisAutor.nombre(), paisAutor.pais()));
    return paises;
  }

  /**
   * Lanza la búsqueda en segundo plano. Si ya hay una en curso, se repite al
   * acabar, para incluir los autores recopilados mientras tanto.
   */
  void lanzaBusqueda() {
    busquedaRepetida.set(true);
    if (busquedaEnCurso.compareAndSet(false, true)) {
      ejecutor.execute(() -> {
        try {
          while (busquedaRepetida.getAndSet(false)) {
            buscaPendientes();
          }
        } finally {
          busquedaEnCurso.set(false);
        }
      });
    }
  }

  /**
   * Busca el país de los autores que lo necesitan, por lotes y por orden de
   * prioridad, y después los continentes de los países nuevos. Un error de
   * Wikidata o de la base de datos detiene la búsqueda, que seguirá la próxima
   * vez que se recopilen los autores.
   */
  void buscaPendientes() {
    try {
      buscaPaisesPendientes();
      Map<String, PaisAutor> paisesAutores = new HashMap<>(semilla.entradas());
      paisesAutores.putAll(repositorio.leeTodos());
      continentesService.buscaPendientes(paisesAutores.values());
    } catch (InterruptedException e) {
      Thread.currentThread()
          .interrupt();
      log.warn("Búsqueda del país de los autores interrumpida");
    } catch (IOException | ErrorPaisesAutores e) {
      log.error("Búsqueda del país de los autores detenida: {}", e.getMessage());
      log.debug("Error detallado", e);
    }
  }

  private void buscaPaisesPendientes() throws IOException, InterruptedException {
    Map<String, PaisAutor> guardados = repositorio.leeTodos();
    Map<String, PaisAutor> deSemilla = semilla.entradas();
    LocalDateTime ahora = LocalDateTime.now();
    List<String> pendientes = bibliotecaService.nombresAutoresPorPrioridad()
        .stream()
        .filter(nombre -> necesitaBusqueda(guardados.get(nombre), deSemilla.containsKey(nombre), ahora))
        .toList();
    if (pendientes.isEmpty()) {
      log.debug("No hay autores pendientes de buscar su país");
      return;
    }
    log.info("Buscando en Wikidata el país de {} autores...", pendientes.size());
    for (int inicio = 0; inicio < pendientes.size(); inicio += TAMANO_LOTE) {
      if (inicio > 0) {
        Thread.sleep(pausaEntreLotes.toMillis());
      }
      buscaLote(pendientes.subList(inicio, Math.min(inicio + TAMANO_LOTE, pendientes.size())));
    }
    log.info("Búsqueda del país de los autores terminada");
  }

  private void buscaLote(List<String> lote) throws IOException, InterruptedException {
    Map<String, ResultadoPais> resultados = consultaConEsperas(lote);
    LocalDateTime ahora = LocalDateTime.now();
    repositorio.guardaBusqueda(resultados.entrySet()
        .stream()
        .map(entrada -> new PaisAutor(entrada.getKey(), entrada.getValue()
            .idWikidata(),
            entrada.getValue()
                .pais(),
            entrada.getValue()
                .estado(),
            ahora))
        .toList());
    // Se releen para no pisar un país fijado a mano durante la consulta
    bibliotecaService.asignaPaisesAutores(paisesConocidos(Map.of(), repositorio.lee(lote)));
    log.debug("Buscado el país de {} autores", lote.size());
  }

  private Map<String, ResultadoPais> consultaConEsperas(List<String> lote) throws IOException, InterruptedException {
    for (int intento = 1;; intento++) {
      try {
        return consultaWikidata.buscaPaises(lote);
      } catch (LimiteExcedido e) {
        if (intento >= MAXIMO_INTENTOS_POR_LOTE) {
          throw e;
        }
        Duration espera = e.getEspera()
            .compareTo(ESPERA_MAXIMA_POR_LIMITE) > 0 ? ESPERA_MAXIMA_POR_LIMITE : e.getEspera();
        log.warn("{}: esperando {} s", e.getMessage(), espera.toSeconds());
        Thread.sleep(espera.toMillis());
      }
    }
  }

  /**
   * Detiene la búsqueda en curso al cerrar la aplicación.
   */
  @PreDestroy
  public void detiene() {
    ejecutor.shutdownNow();
  }
}
