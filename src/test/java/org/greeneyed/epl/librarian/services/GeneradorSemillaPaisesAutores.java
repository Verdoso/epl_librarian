package org.greeneyed.epl.librarian.services;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.LimiteExcedido;
import org.greeneyed.epl.librarian.services.ConsultaWikidata.ResultadoPais;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;
import org.mapstruct.factory.Mappers;

import tools.jackson.databind.json.JsonMapper;

/**
 * Herramienta de desarrollo que genera la lista inicial de países de los
 * autores ({@link SemillaPaisesAutores#RECURSO}) a partir del catálogo de
 * ePubLibre, para distribuirla con la aplicación.
 * <p>
 * Lee los autores del backup del catálogo que guarda la aplicación en el
 * directorio temporal y busca en Wikidata solo los que aún no están en la
 * lista, de manera que regenerarla con un catálogo nuevo solo consulta los
 * autores nuevos. Guarda el progreso cada pocos lotes: si se interrumpe, se
 * puede volver a lanzar y sigue donde iba.
 * <p>
 * Después completa la lista de continentes ({@link ListaContinentes#RECURSO})
 * con los países de la lista que no estén en ella, buscados en Wikidata y
 * pendientes de revisar.
 * <p>
 * Uso, desde la raíz del proyecto:
 *
 * <pre>
 * mvn -Pcli test-compile exec:java -Dexec.classpathScope=test \
 *   -Dexec.mainClass=org.greeneyed.epl.librarian.services.GeneradorSemillaPaisesAutores \
 *   -Dexec.args="[opciones]"
 * </pre>
 *
 * Opciones:
 * <ul>
 * <li>{@code --catalogo <fichero>}: backup del catálogo
 * ({@code Libros*.1.epl_bck}); por defecto, el más reciente del directorio
 * temporal.</li>
 * <li>{@code --semilla <fichero>}: lista que se completa; por defecto,
 * {@code src/main/resources/paises-autores.tsv.gz}.</li>
 * <li>{@code --salida <fichero>}: dónde se escribe; por defecto, la misma
 * lista.</li>
 * <li>{@code --muestra <n>}: busca solo {@code n} autores al azar de los que
 * faltan, para probar la cobertura sin consultar todo el catálogo.</li>
 * <li>{@code --reintenta}: vuelve a buscar también los no encontrados y los
 * ambiguos de la lista.</li>
 * <li>{@code --continentes <fichero>}: lista de continentes que se completa;
 * por defecto, {@code src/main/resources/continentes.tsv}.</li>
 * <li>{@code --pausa <ms>}: pausa entre lotes; por defecto, 1000.</li>
 * </ul>
 */
public final class GeneradorSemillaPaisesAutores {

  private static final String AUTOR_INDETERMINADO = "AA. VV.";
  private static final String PREFIJO_BACKUP = "Libros";
  private static final String SUFIJO_BACKUP = ".epl_bck";
  private static final Path SEMILLA_POR_DEFECTO = Path.of("src", "main", "resources", SemillaPaisesAutores.RECURSO);
  private static final Path CONTINENTES_POR_DEFECTO = Path.of("src", "main", "resources", ListaContinentes.RECURSO);
  private static final int LOTES_ENTRE_GUARDADOS = 10;
  private static final int MAXIMO_INTENTOS_POR_LOTE = 5;
  private static final Duration ESPERA_TRAS_ERROR = Duration.ofSeconds(30);
  private static final long SEMILLA_ALEATORIA = 42L;
  private static final int EJEMPLOS_POR_ESTADO = 15;

  private GeneradorSemillaPaisesAutores() {
  }

  /** Opciones de la línea de órdenes. */
  private record Opciones(File catalogo, Path semilla, Path salida, Path continentes, Integer muestra, boolean reintenta, Duration pausa) {

    static Opciones de(String[] argumentos) throws IOException {
      Map<String, String> valores = new HashMap<>();
      boolean reintenta = false;
      for (int indice = 0; indice < argumentos.length; indice++) {
        String argumento = argumentos[indice];
        if ("--reintenta".equals(argumento)) {
          reintenta = true;
        } else if (argumento.startsWith("--") && indice + 1 < argumentos.length) {
          valores.put(argumento, argumentos[++indice]);
        } else {
          throw new IllegalArgumentException("Argumento no válido: " + argumento);
        }
      }
      Path semilla = Path.of(valores.getOrDefault("--semilla", SEMILLA_POR_DEFECTO.toString()));
      File catalogo = valores.containsKey("--catalogo") ? new File(valores.get("--catalogo")) : backupMasReciente();
      return new Opciones(catalogo, semilla, Path.of(valores.getOrDefault("--salida", semilla.toString())),
          Path.of(valores.getOrDefault("--continentes", CONTINENTES_POR_DEFECTO.toString())),
          valores.containsKey("--muestra") ? Integer.valueOf(valores.get("--muestra")) : null, reintenta,
          Duration.ofMillis(Long.parseLong(valores.getOrDefault("--pausa", "1000"))));
    }
  }

  /**
   * Genera o completa la lista inicial de países de los autores y la lista de
   * continentes de los países.
   *
   * @param argumentos opciones descritas en la documentación de la clase
   * @throws IOException          si no se puede leer el catálogo o escribir la
   *                              lista
   * @throws InterruptedException si se interrumpe la espera entre lotes
   */
  public static void main(String[] argumentos) throws IOException, InterruptedException {
    Opciones opciones = Opciones.de(argumentos);
    List<String> autores = autoresDelCatalogo(opciones.catalogo());
    Map<String, PaisAutor> lista = Files.exists(opciones.semilla()) ? leeLista(opciones.semilla()) : new TreeMap<>();
    List<String> pendientes = pendientes(autores, lista, opciones);
    System.out.printf("Catálogo %s: %d autores. En la lista: %d. A buscar: %d.%n", opciones.catalogo()
        .getName(), autores.size(), lista.size(), pendientes.size());
    Instant inicio = Instant.now();
    Map<String, PaisAutor> nuevos = busca(pendientes, lista, opciones);
    escribeLista(lista, opciones.salida());
    informa(nuevos, Duration.between(inicio, Instant.now()), opciones.salida());
    completaContinentes(lista.values(), opciones.continentes(), opciones.pausa());
  }

  /**
   * Busca en Wikidata los continentes de los países de la lista que no están en
   * la lista de continentes y los añade a esta, pendientes de revisar.
   */
  private static void completaContinentes(Collection<PaisAutor> paisesAutores,
      Path fichero,
      Duration pausa) throws IOException, InterruptedException {
    Map<String, ContinentesPais> enFichero = ListaContinentes.lee(fichero);
    Map<String, List<String>> pendientes = ContinentesService.autoresPorPais(paisesAutores, pais -> !enFichero.containsKey(pais));
    if (pendientes.isEmpty()) {
      System.out.printf("No hay países nuevos para %s%n", fichero);
      return;
    }
    System.out.printf("Buscando el continente de %d países nuevos...%n", pendientes.size());
    ConsultaWikidata consulta = new ConsultaWikidata(JsonMapper.builder()
        .build());
    Map<String, ContinentesPais> nuevos = ContinentesService.busca(ids -> conEsperas(() -> consulta.buscaContinentes(ids)), pendientes, pausa);
    nuevos.values()
        .forEach(continentesPais -> enFichero.put(continentesPais.pais(),
            new ContinentesPais(continentesPais.pais(), continentesPais.continentes(), continentesPais.estado(), null)));
    ListaContinentes.escribe(enFichero.values(), fichero);
    System.out.printf("Añadidos a %s %d países pendientes de revisar; sin continente: %s%n", fichero, nuevos.size(), nuevos.values()
        .stream()
        .filter(continentesPais -> continentesPais.continentes()
            .isEmpty())
        .map(ContinentesPais::pais)
        .collect(Collectors.joining(", ")));
  }

  private static File backupMasReciente() throws IOException {
    File[] backups = new File(System.getProperty("java.io.tmpdir")).listFiles(fichero -> fichero.getName()
        .startsWith(PREFIJO_BACKUP)
        && fichero.getName()
            .endsWith(SUFIJO_BACKUP));
    if (backups == null || backups.length == 0) {
      throw new IOException("No hay ningún backup del catálogo en el directorio temporal: arranca la aplicación o indica --catalogo");
    }
    return Arrays.stream(backups)
        .max(Comparator.comparingLong(File::lastModified))
        .orElseThrow();
  }

  /**
   * Lee los autores del backup del catálogo, separados como hace la aplicación,
   * sin repetir y sin los autores indeterminados, de más a menos libros.
   */
  private static List<String> autoresDelCatalogo(File catalogo) throws IOException {
    MapperService mapper = Mappers.getMapper(MapperService.class);
    Map<String, Long> librosPorAutor = leeBackup(catalogo).stream()
        .map(mapper::from)
        .map(Libro::getListaAutores)
        .flatMap(List::stream)
        .map(String::trim)
        .filter(autor -> !autor.isEmpty() && !AUTOR_INDETERMINADO.equals(autor))
        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    return librosPorAutor.entrySet()
        .stream()
        .sorted(Map.Entry.<String, Long>comparingByValue()
            .reversed()
            .thenComparing(Map.Entry.comparingByKey()))
        .map(Map.Entry::getKey)
        .toList();
  }

  private static List<LibroCSV> leeBackup(File catalogo) throws IOException {
    List<LibroCSV> libros = new ArrayList<>();
    try (ObjectInputStream entrada = new ObjectInputStream(new BufferedInputStream(new FileInputStream(catalogo)))) {
      entrada.setObjectInputFilter(EplCSVProcessor.FILTRO_BACKUP);
      while (true) {
        libros.add((LibroCSV) entrada.readObject());
      }
    } catch (EOFException e) {
      // El backup no marca el final: se lee hasta que se acaba el fichero
      return libros;
    } catch (ClassNotFoundException e) {
      throw new IOException("Backup del catálogo con un formato inesperado", e);
    }
  }

  private static List<String> pendientes(List<String> autores,
      Map<String, PaisAutor> lista,
      Opciones opciones) {
    List<String> pendientes = new ArrayList<>(autores.stream()
        .filter(autor -> !lista.containsKey(autor) || (opciones.reintenta() && lista.get(autor)
            .estado()
            .esReintentable()))
        .toList());
    if (opciones.muestra() != null && opciones.muestra() < pendientes.size()) {
      Collections.shuffle(pendientes, new Random(SEMILLA_ALEATORIA));
      return pendientes.subList(0, opciones.muestra());
    }
    return pendientes;
  }

  private static Map<String, PaisAutor> busca(List<String> pendientes,
      Map<String, PaisAutor> lista,
      Opciones opciones) throws IOException, InterruptedException {
    Map<String, PaisAutor> nuevos = new TreeMap<>();
    ConsultaWikidata consulta = new ConsultaWikidata(JsonMapper.builder()
        .build());
    for (int inicio = 0, lote = 1; inicio < pendientes.size(); inicio += PaisAutorService.TAMANO_LOTE, lote++) {
      if (inicio > 0) {
        Thread.sleep(opciones.pausa()
            .toMillis());
      }
      List<String> nombres = pendientes.subList(inicio, Math.min(inicio + PaisAutorService.TAMANO_LOTE, pendientes.size()));
      LocalDateTime ahora = LocalDateTime.now();
      try {
        consultaConEsperas(consulta, nombres).forEach((nombre,
            resultado) -> nuevos.put(nombre, new PaisAutor(nombre, resultado.idWikidata(), resultado.pais(), resultado.estado(), ahora)));
      } catch (IOException e) {
        System.err.printf("Búsqueda detenida en el lote %d: %s. Se guarda lo encontrado hasta ahora.%n", lote, e.getMessage());
        break;
      }
      lista.putAll(nuevos);
      System.out.printf("Lote %d: %d de %d autores buscados%n", lote, Math.min(inicio + PaisAutorService.TAMANO_LOTE, pendientes.size()),
          pendientes.size());
      if (lote % LOTES_ENTRE_GUARDADOS == 0) {
        escribeLista(lista, opciones.salida());
      }
    }
    lista.putAll(nuevos);
    return nuevos;
  }

  /** Consulta a Wikidata que se puede reintentar. */
  @FunctionalInterface
  private interface Consulta<T> {
    T ejecuta() throws IOException;
  }

  private static Map<String, ResultadoPais> consultaConEsperas(ConsultaWikidata consulta,
      List<String> nombres) throws IOException, InterruptedException {
    return conEsperas(() -> consulta.buscaPaises(nombres));
  }

  /**
   * Ejecuta una consulta a Wikidata, reintentándola si falla con esperas
   * crecientes o con la que pida Wikidata.
   */
  private static <T> T conEsperas(Consulta<T> consulta) throws IOException, InterruptedException {
    for (int intento = 1;; intento++) {
      try {
        return consulta.ejecuta();
      } catch (IOException e) {
        // Además de los límites de uso, Wikidata falla a veces de forma pasajera (502,
        // 503...)
        if (intento >= MAXIMO_INTENTOS_POR_LOTE) {
          throw e;
        }
        Duration espera = e instanceof LimiteExcedido limite ? limite.getEspera() : ESPERA_TRAS_ERROR.multipliedBy(intento);
        System.err.printf("%s: reintento %d dentro de %d s%n", e.getMessage(), intento, espera.toSeconds());
        Thread.sleep(espera.toMillis());
      }
    }
  }

  private static Map<String, PaisAutor> leeLista(Path fichero) throws IOException {
    try (InputStream entrada = Files.newInputStream(fichero)) {
      return new TreeMap<>(SemillaPaisesAutores.lee(entrada));
    }
  }

  private static void escribeLista(Map<String, PaisAutor> lista,
      Path fichero) throws IOException {
    Path temporal = fichero.resolveSibling(fichero.getFileName() + ".tmp");
    if (fichero.getParent() != null) {
      Files.createDirectories(fichero.getParent());
    }
    try (OutputStream salida = new FileOutputStream(temporal.toFile())) {
      SemillaPaisesAutores.escribe(lista.values(), salida);
    }
    Files.move(temporal, fichero, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  }

  private static void informa(Map<String, PaisAutor> nuevos,
      Duration tiempo,
      Path salida) {
    Map<EstadoPaisAutor, List<PaisAutor>> porEstado = new EnumMap<>(EstadoPaisAutor.class);
    nuevos.values()
        .forEach(paisAutor -> porEstado.computeIfAbsent(paisAutor.estado(), estado -> new ArrayList<>())
            .add(paisAutor));
    System.out.printf("%nBuscados %d autores en %d s. Lista guardada en %s%n", nuevos.size(), tiempo.toSeconds(), salida.toAbsolutePath());
    porEstado.forEach((estado,
        paises) -> {
      System.out.printf("%n%s: %d (%.1f %%)%n", estado, paises.size(), 100.0 * paises.size() / Math.max(1, nuevos.size()));
      paises.stream()
          .limit(EJEMPLOS_POR_ESTADO)
          .forEach(paisAutor -> System.out.printf("  %s -> %s%n", paisAutor.nombre(), paisAutor.pais() == null ? "" : paisAutor.pais()));
    });
  }
}
