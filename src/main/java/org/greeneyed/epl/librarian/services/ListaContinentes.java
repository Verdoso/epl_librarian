package org.greeneyed.epl.librarian.services;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoContinentes;
import org.greeneyed.epl.librarian.model.Pais;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Lista de los continentes de cada país, revisada en desarrollo y distribuida
 * con la aplicación ({@value #RECURSO}). Tiene prioridad sobre los continentes
 * que encuentra cada usuario en Wikidata.
 * <p>
 * Es un fichero de texto UTF-8 con una línea por país y los campos separados
 * por tabuladores: país, continentes separados por comas (vacío si no tiene) y
 * estado ({@link EstadoContinentes}). Las líneas que empiezan por {@code #} son
 * comentarios.
 */
@Component
@Slf4j
public class ListaContinentes {

  /** Recurso del classpath con la lista que se distribuye. */
  public static final String RECURSO = "continentes.tsv";

  private static final String SEPARADOR = "\t";
  private static final String COMENTARIO = "#";
  private static final String CABECERA = """
      # Continentes de los países de los autores. Los países en estado ENCONTRADO o NO_ENCONTRADO
      # vienen de Wikidata y están pendientes de revisar: al revisarlos, pasarlos a REVISADO.
      # pais\tcontinentes\testado
      """;
  private static final int CAMPOS = 3;

  private final String recurso;
  private volatile Map<String, ContinentesPais> entradas;

  /**
   * Crea la lista a partir de un recurso del classpath.
   *
   * @param recurso nombre del recurso; por defecto, {@value #RECURSO}
   */
  public ListaContinentes(@Value("${lista_continentes:" + RECURSO + "}") String recurso) {
    this.recurso = recurso;
  }

  /**
   * Devuelve los países de la lista, leyéndola la primera vez.
   *
   * @return continentes por país; vacío si la aplicación no incluye la lista o no
   *         se puede leer
   */
  public Map<String, ContinentesPais> entradas() {
    Map<String, ContinentesPais> leidas = entradas;
    if (leidas == null) {
      synchronized (this) {
        if (entradas == null) {
          entradas = leeRecurso();
        }
        leidas = entradas;
      }
    }
    return leidas;
  }

  private Map<String, ContinentesPais> leeRecurso() {
    try (InputStream contenido = ListaContinentes.class.getClassLoader()
        .getResourceAsStream(recurso)) {
      if (contenido == null) {
        log.info("La aplicación no incluye la lista de continentes de los países ({})", recurso);
        return Map.of();
      }
      Map<String, ContinentesPais> leidas = lee(new InputStreamReader(contenido, StandardCharsets.UTF_8));
      log.info("Leída la lista con los continentes de {} países", leidas.size());
      return leidas;
    } catch (IOException e) {
      log.error("Error leyendo la lista de continentes de los países: {}", e.getMessage());
      log.debug("Error detallado", e);
      return Map.of();
    }
  }

  /**
   * Lee una lista de continentes. Las líneas mal formadas se descartan.
   *
   * @param entrada contenido de la lista
   * @return continentes por país, ordenados por país
   * @throws IOException si no se puede leer
   */
  public static Map<String, ContinentesPais> lee(Reader entrada) throws IOException {
    Map<String, ContinentesPais> leidas = new TreeMap<>();
    BufferedReader lector = new BufferedReader(entrada);
    String linea;
    while ((linea = lector.readLine()) != null) {
      if (!linea.isBlank() && !linea.startsWith(COMENTARIO)) {
        ContinentesPais continentesPais = interpretaLinea(linea);
        if (continentesPais != null) {
          leidas.put(continentesPais.pais(), continentesPais);
        }
      }
    }
    return leidas;
  }

  private static ContinentesPais interpretaLinea(String linea) {
    String[] campos = linea.split(SEPARADOR, -1);
    if (campos.length != CAMPOS || campos[0].isBlank()) {
      log.warn("Línea incorrecta en la lista de continentes: {}", linea);
      return null;
    }
    try {
      return new ContinentesPais(campos[0].strip(), Pais.separa(campos[1]), EstadoContinentes.valueOf(campos[2].strip()), null);
    } catch (IllegalArgumentException e) {
      log.warn("Estado incorrecto en la lista de continentes: {}", linea);
      return null;
    }
  }

  /**
   * Lee una lista de continentes de un fichero.
   *
   * @param fichero fichero de la lista
   * @return continentes por país; vacío si el fichero no existe
   * @throws IOException si no se puede leer
   */
  public static Map<String, ContinentesPais> lee(Path fichero) throws IOException {
    if (!Files.exists(fichero)) {
      return new TreeMap<>();
    }
    try (Reader entrada = Files.newBufferedReader(fichero, StandardCharsets.UTF_8)) {
      return lee(entrada);
    }
  }

  /**
   * Escribe una lista de continentes, ordenada por país.
   *
   * @param continentes países a escribir
   * @param salida      destino de la lista
   * @throws IOException si no se puede escribir
   */
  public static void escribe(Collection<ContinentesPais> continentes,
      Writer salida) throws IOException {
    BufferedWriter escritor = new BufferedWriter(salida);
    escritor.write(CABECERA);
    for (ContinentesPais continentesPais : continentes.stream()
        .sorted(Comparator.comparing(ContinentesPais::pais))
        .toList()) {
      escritor.write(limpia(continentesPais.pais()) + SEPARADOR + limpia(String.join(Pais.SEPARADOR, continentesPais.continentes())) + SEPARADOR
          + continentesPais.estado()
              .name());
      escritor.newLine();
    }
    escritor.flush();
  }

  /**
   * Escribe una lista de continentes en un fichero, sustituyéndolo de una vez
   * para no dejarlo a medias si falla.
   *
   * @param continentes países a escribir
   * @param fichero     fichero de la lista
   * @throws IOException si no se puede escribir
   */
  public static void escribe(Collection<ContinentesPais> continentes,
      Path fichero) throws IOException {
    Path temporal = fichero.resolveSibling(fichero.getFileName() + ".tmp");
    try (Writer salida = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
      escribe(continentes, salida);
    }
    Files.move(temporal, fichero, StandardCopyOption.REPLACE_EXISTING);
  }

  private static String limpia(String valor) {
    return valor.replaceAll("[\\t\\r\\n]", " ");
  }
}
