package org.greeneyed.epl.librarian.services;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.ReadLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.WriteLock;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.greeneyed.epl.librarian.controller.PreferencesAPIController.ValoresPorDefecto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

@Configuration
@Data
@Slf4j
@Service
public class PreferencesService implements EnvironmentAware {

  @Value("${superportable:false}")
  private boolean superPortable;

  @Value("${can_reload_epl:false}")
  private boolean reloadEPLEnabled;

  private Environment environment;

  static final String IDIOMAS_PREFERIDOS_KEY = "idiomas_preferidos";
  static final String IDIOMAS_PREFERIDOS_MARCADO_KEY = "idiomas_preferidos_marcado";
  static final String DESCARTADOS_OCULTOS_KEY = "libros_descartados";
  static final String DESCARTADOS_OCULTOS_MARCADO_KEY = "descartados_ocultos_marcado";
  static final String AUTORES_PREFERIDOS_KEY = "autores_preferidos";
  static final String AUTORES_PREFERIDOS_MARCADO_KEY = "autores_preferidos_marcado";
  static final String GENEROS_PREFERIDOS_KEY = "generos_preferidos";
  static final String GENEROS_PREFERIDOS_MARCADO_KEY = "generos_preferidos_marcado";
  static final String SOLO_NO_EN_PROPIEDAD_MARCADO_KEY = "solo_no_en_propiedad_marcado";

  static final String CALIBRE_HOME_KEY = "calibre_home";
  static final String CALIBRE_UPDATING_KEY = "calibre_update";
  static final String CALIBRE_ETIQUETAS_IGNORADAS_KEY = "calibre_etiquetas_ignoradas";
  static final String SKIP_VERSION_CHECK_KEY = "skip_version_check";
  static final String THUMBNAILS_IN_MAIN_KEY = "thumbnails_in_main";
  static final String CAN_RELOAD_FROM_EPL = "can_reload_epl";

  private static final String ERROR_DETALLADO = "Error detallado";

  private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
  private File preferencesFile;
  private final Properties preferences = new Properties();

  private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
  private final WriteLock writeLock = lock.writeLock();
  private final ReadLock readLock = lock.readLock();

  private final Set<String> idiomasPreferidos = new HashSet<>();
  private Boolean idiomasPreferidosMarcado;
  private final Set<String> autoresPreferidos = new HashSet<>();
  private Boolean autoresPreferidosMarcado;
  private final Set<String> generosPreferidos = new HashSet<>();
  private Boolean generosPreferidosMarcado;
  private final Set<Integer> descartadosOcultos = new HashSet<>();
  private Boolean descartadosOcultosMarcado;
  private Boolean soloNoEnPropiedadMarcado;

  @PostConstruct
  public void postConstruct() throws IOException {
    preferencesFile = findPreferencesFile(superPortable, environment);
    log.info("Leyendo preferencias desde {}", preferencesFile.getAbsolutePath());
    if (preferencesFile.exists()) {
      leerYCargarPreferencias();
    } else {
      log.info("Inicializando fichero de preferencias...");
      if (preferencesFile.getParentFile()
          .mkdirs()) {
        guardarPreferencias();
      }
    }
  }

  private void leerYCargarPreferencias() {
    writeLock.lock();
    try (FileInputStream theFIS = new FileInputStream(preferencesFile)) {
      // Properties.store(OutputStream) escribe en ISO-8859-1: se lee con la misma
      // codificación
      preferences.load(theFIS);
      cargarPreferencias();
    } catch (Exception e) {
      log.error("No se han podido leer las preferencias: {}", e.getMessage());
      log.trace(ERROR_DETALLADO, e);
    } finally {
      writeLock.unlock();
    }
  }

  void cargarPreferencias() {
    writeLock.lock();
    try {
      idiomasPreferidos.addAll(leerIdiomasPreferidos(preferences));
      descartadosOcultos.addAll(leerDescartadosOcultos(preferences));
      autoresPreferidos.addAll(leerAutoresPreferidos(preferences));
      generosPreferidos.addAll(leerGenerosPreferidos(preferences));
      idiomasPreferidosMarcado = Boolean.valueOf(preferences.getProperty(IDIOMAS_PREFERIDOS_MARCADO_KEY));
      autoresPreferidosMarcado = Boolean.valueOf(preferences.getProperty(AUTORES_PREFERIDOS_MARCADO_KEY));
      generosPreferidosMarcado = Boolean.valueOf(preferences.getProperty(GENEROS_PREFERIDOS_MARCADO_KEY));
      descartadosOcultosMarcado = Boolean.valueOf(preferences.getProperty(DESCARTADOS_OCULTOS_MARCADO_KEY));
      soloNoEnPropiedadMarcado = Boolean.valueOf(preferences.getProperty(SOLO_NO_EN_PROPIEDAD_MARCADO_KEY));
    } finally {
      writeLock.unlock();
    }
  }

  private Set<String> leerIdiomasPreferidos(Properties preferences) {
    readLock.lock();
    Set<String> result = Collections.emptySet();
    try {
      if (preferences.containsKey(IDIOMAS_PREFERIDOS_KEY)) {
        result = new HashSet<>(Stream.of(preferences.getProperty(IDIOMAS_PREFERIDOS_KEY)
            .split(","))
            .filter(StringUtils::isNotBlank)
            .collect(Collectors.toList()));
      }
    } catch (Exception e) {
      log.error("Error parseando idioma preferidos: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      readLock.unlock();
    }
    return result;
  }

  private Set<Integer> leerDescartadosOcultos(Properties preferences) {
    readLock.lock();
    Set<Integer> result = Collections.emptySet();
    try {
      if (preferences.containsKey(DESCARTADOS_OCULTOS_KEY)) {
        result = new HashSet<>(Stream.of(preferences.getProperty(DESCARTADOS_OCULTOS_KEY)
            .split(","))
            .filter(StringUtils::isNotBlank)
            .map(Integer::parseInt)
            .collect(Collectors.toList()));
      }
    } catch (Exception e) {
      log.error("Error parseando libros descartados: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      readLock.unlock();
    }
    return result;
  }

  private Set<String> leerAutoresPreferidos(Properties preferences) {
    readLock.lock();
    Set<String> result = Collections.emptySet();
    try {
      if (preferences.containsKey(AUTORES_PREFERIDOS_KEY)) {
        result = new HashSet<>(Stream.of(preferences.getProperty(AUTORES_PREFERIDOS_KEY)
            .split(","))
            .filter(StringUtils::isNotBlank)
            .collect(Collectors.toList()));
      }
    } catch (Exception e) {
      log.error("Error parseando autores preferidos: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      readLock.unlock();
    }
    return result;
  }

  private Set<String> leerGenerosPreferidos(Properties preferences) {
    readLock.lock();
    Set<String> result = Collections.emptySet();
    try {
      if (preferences.containsKey(GENEROS_PREFERIDOS_KEY)) {
        result = new HashSet<>(Stream.of(preferences.getProperty(GENEROS_PREFERIDOS_KEY)
            .split(","))
            .filter(StringUtils::isNotBlank)
            .collect(Collectors.toList()));
      }
    } catch (Exception e) {
      log.error("Error parseando autores preferidos: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      readLock.unlock();
    }
    return result;
  }

  /**
   * Devuelve una copia inmutable de los idiomas preferidos.
   *
   * @return conjunto de los idiomas preferidos
   */
  public Set<String> getIdiomasPreferidos() {
    readLock.lock();
    try {
      return Set.copyOf(idiomasPreferidos);
    } finally {
      readLock.unlock();
    }
  }

  /**
   * Devuelve una copia inmutable de los autores preferidos.
   *
   * @return conjunto de los autores preferidos
   */
  public Set<String> getAutoresPreferidos() {
    readLock.lock();
    try {
      return Set.copyOf(autoresPreferidos);
    } finally {
      readLock.unlock();
    }
  }

  /**
   * Devuelve una copia inmutable de los géneros preferidos.
   *
   * @return conjunto de los géneros preferidos
   */
  public Set<String> getGenerosPreferidos() {
    readLock.lock();
    try {
      return Set.copyOf(generosPreferidos);
    } finally {
      readLock.unlock();
    }
  }

  /**
   * Devuelve una copia inmutable de los identificadores de los libros
   * descartados.
   *
   * @return conjunto de los identificadores de los libros descartados
   */
  public Set<Integer> getDescartadosOcultos() {
    readLock.lock();
    try {
      return Set.copyOf(descartadosOcultos);
    } finally {
      readLock.unlock();
    }
  }

  public boolean isUpdatingCalibre() {
    readLock.lock();
    try {
      final String property = preferences.getProperty(CALIBRE_UPDATING_KEY);
      return Boolean.parseBoolean(property);
    } finally {
      readLock.unlock();
    }
  }

  /**
   * Devuelve las etiquetas de Calibre que no se han de tratar como géneros,
   * indicadas separadas por comas en la propiedad
   * {@value #CALIBRE_ETIQUETAS_IGNORADAS_KEY}.
   *
   * @return etiquetas ignoradas, sin espacios sobrantes; vacío si no hay ninguna
   */
  public Set<String> getEtiquetasCalibreIgnoradas() {
    readLock.lock();
    try {
      final String property = preferences.getProperty(CALIBRE_ETIQUETAS_IGNORADAS_KEY);
      if (StringUtils.isBlank(property)) {
        return Set.of();
      }
      return Stream.of(property.split(","))
          .map(String::trim)
          .filter(StringUtils::isNotBlank)
          .collect(Collectors.toUnmodifiableSet());
    } finally {
      readLock.unlock();
    }
  }

  public Optional<File> getBDDCalibre() {
    File calibre = null;
    readLock.lock();
    try {
      // Si nos estamos ejecutando dentro de docker, entonces el directorio del
      // calibre lo sacamos del mapeo que haya hecho el usuario al volumen /calibre
      if (DataLoaderService.isRunningInsideDocker(environment)) {
        final Path calibreHomePath = Path.of("/calibre");
        File calibreHome = calibreHomePath.toFile();
        if (calibreHome.exists() && calibreHome.isDirectory()) {
          calibre = comprobarBDDCalibre(calibreHome);
        } else {
          log.warn("No existe directorio mapeado para la configuración del calibre: {}. Ignoraremos la configuraci\u00f3n de calibre",
              calibreHome.getAbsolutePath());
        }
      } else if (preferences.containsKey(CALIBRE_HOME_KEY)) {
        File temp = new File(preferences.getProperty(CALIBRE_HOME_KEY));
        if (temp.exists() && temp.isDirectory()) {
          calibre = comprobarBDDCalibre(temp);
        } else {
          log.error("El directorio especificado no existe: {}. Ignoraremos la configuraci\u00f3n de calibre", temp.getAbsolutePath());
        }
      }
    } finally {
      readLock.unlock();
    }
    return Optional.ofNullable(calibre);
  }

  private File comprobarBDDCalibre(File temp) {
    File calibre = null;
    File bddCalibre = new File(temp, "metadata.db");
    if (bddCalibre.exists() && bddCalibre.isFile() && bddCalibre.canRead()) {
      calibre = bddCalibre;
      log.info("Base de datos de Calibre encontrada correctamente: {}", bddCalibre.getAbsolutePath());
    } else {
      log.error("La BDD no se encuentra en el directorio especificado o no es legible: {}. Ignoraremos la configuraci\u00f3n de calibre",
          bddCalibre.getAbsolutePath());
    }
    return calibre;
  }

  public void setDescarte(Integer libroId,
      boolean descartado) {
    writeLock.lock();
    try {
      if (descartado) {
        this.descartadosOcultos.add(libroId);
      } else {
        this.descartadosOcultos.remove(libroId);
      }
      preferences.setProperty(DESCARTADOS_OCULTOS_KEY, this.descartadosOcultos.stream()
          .map(i -> Integer.toString(i))
          .collect(Collectors.joining(",")));
      guardarPreferencias();
    } catch (Exception e) {
      log.error("Error parseando libros descartados: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      writeLock.unlock();
    }
  }

  /**
   * Actualiza y guarda el valor por defecto del marcado correspondiente; solo
   * escribe en el fichero si el valor cambia.
   *
   * @param newIdiomasPreferidosMarcado nuevo valor, o nulo para eliminarlo
   */
  public void actualizarIdiomasPreferidosMarcado(Boolean newIdiomasPreferidosMarcado) {
    actualizarMarcado(IDIOMAS_PREFERIDOS_MARCADO_KEY, newIdiomasPreferidosMarcado, this::setIdiomasPreferidosMarcado);
  }

  /**
   * Actualiza y guarda el valor por defecto del marcado correspondiente; solo
   * escribe en el fichero si el valor cambia.
   *
   * @param newAutoresPreferidosMarcado nuevo valor, o nulo para eliminarlo
   */
  public void actualizarAutoresPreferidosMarcado(Boolean newAutoresPreferidosMarcado) {
    actualizarMarcado(AUTORES_PREFERIDOS_MARCADO_KEY, newAutoresPreferidosMarcado, this::setAutoresPreferidosMarcado);
  }

  /**
   * Actualiza y guarda el valor por defecto del marcado correspondiente; solo
   * escribe en el fichero si el valor cambia.
   *
   * @param newGenerosPreferidosMarcado nuevo valor, o nulo para eliminarlo
   */
  public void actualizarGenerosPreferidosMarcado(Boolean newGenerosPreferidosMarcado) {
    actualizarMarcado(GENEROS_PREFERIDOS_MARCADO_KEY, newGenerosPreferidosMarcado, this::setGenerosPreferidosMarcado);
  }

  /**
   * Actualiza y guarda el valor por defecto del marcado correspondiente; solo
   * escribe en el fichero si el valor cambia.
   *
   * @param newDescartadosOcultosMarcado nuevo valor, o nulo para eliminarlo
   */
  public void actualizarDescartadosOcultosMarcado(Boolean newDescartadosOcultosMarcado) {
    actualizarMarcado(DESCARTADOS_OCULTOS_MARCADO_KEY, newDescartadosOcultosMarcado, this::setDescartadosOcultosMarcado);
  }

  /**
   * Actualiza y guarda el valor por defecto del marcado correspondiente; solo
   * escribe en el fichero si el valor cambia.
   *
   * @param newSoloNoEnPropiedadMarcado nuevo valor, o nulo para eliminarlo
   */
  public void actualizarSoloNoEnPropiedadMarcado(Boolean newSoloNoEnPropiedadMarcado) {
    actualizarMarcado(SOLO_NO_EN_PROPIEDAD_MARCADO_KEY, newSoloNoEnPropiedadMarcado, this::setSoloNoEnPropiedadMarcado);
  }

  public void actualizarAutoresPreferidos(Set<String> autoresPreferidosToAdd,
      Set<String> autoresPreferidosToRemove) {
    writeLock.lock();
    try {
      if (autoresPreferidosToAdd != null) {
        this.autoresPreferidos.addAll(autoresPreferidosToAdd);
      }
      if (autoresPreferidosToRemove != null) {
        this.autoresPreferidos.removeAll(autoresPreferidosToRemove);
      }
      preferences.setProperty(AUTORES_PREFERIDOS_KEY, this.autoresPreferidos.stream()
          .collect(Collectors.joining(",")));
      guardarPreferencias();
    } catch (Exception e) {
      log.error("Error parseando autores preferidos: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      writeLock.unlock();
    }
  }

  public void actualizarIdiomasPreferidos(Set<String> idiomasPreferidosToAdd,
      Set<String> idiomasNoPreferidosToRemove) {
    writeLock.lock();
    try {
      if (idiomasPreferidosToAdd != null) {
        this.idiomasPreferidos.addAll(idiomasPreferidosToAdd);
      }
      if (idiomasNoPreferidosToRemove != null) {
        this.idiomasPreferidos.removeAll(idiomasNoPreferidosToRemove);
      }
      preferences.setProperty(IDIOMAS_PREFERIDOS_KEY, this.idiomasPreferidos.stream()
          .collect(Collectors.joining(",")));
      guardarPreferencias();
    } catch (Exception e) {
      log.error("Error parseando idiomas preferidos: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      writeLock.unlock();
    }
  }

  public void actualizarGenerosPreferidos(Set<String> generosPreferidosToAdd,
      Set<String> generosNoPreferidosToRemove) {
    writeLock.lock();
    try {
      if (generosPreferidosToAdd != null) {
        this.generosPreferidos.addAll(generosPreferidosToAdd);
      }
      if (generosNoPreferidosToRemove != null) {
        this.generosPreferidos.removeAll(generosNoPreferidosToRemove);
      }
      preferences.setProperty(GENEROS_PREFERIDOS_KEY, this.generosPreferidos.stream()
          .collect(Collectors.joining(",")));
      guardarPreferencias();
    } catch (Exception e) {
      log.error("Error parseando generos preferidos: {}", e.getMessage());
      log.trace("Error detallado", e);
    } finally {
      writeLock.unlock();
    }
  }

  private void actualizarMarcado(String clave,
      Boolean valor,
      Consumer<Boolean> asignador) {
    writeLock.lock();
    try {
      asignador.accept(valor);
      String valorNuevo = valor == null ? null : valor.toString();
      if (!Objects.equals(preferences.getProperty(clave), valorNuevo)) {
        if (valorNuevo == null) {
          preferences.remove(clave);
        } else {
          preferences.setProperty(clave, valorNuevo);
        }
        guardarPreferencias();
      }
    } finally {
      writeLock.unlock();
    }
  }

  private void guardarPreferencias() {
    writeLock.lock();
    try (FileOutputStream theFOS = new FileOutputStream(preferencesFile)) {
      preferences.store(theFOS, "Preferencias de EPL Librarian, edítalas manualmente bajo tu propio riesgo");
      theFOS.flush();
    } catch (Exception e) {
      log.error("No se han podido guardar las preferencias: {}", e.getMessage());
      log.trace(ERROR_DETALLADO, e);
    } finally {
      writeLock.unlock();
    }
  }

  /**
   * Devuelve el directorio donde la aplicación guarda sus datos: el del fichero
   * de preferencias.
   *
   * @return directorio de datos de la aplicación
   */
  public File getDirectorioDatos() {
    return preferencesFile.getParentFile();
  }

  public static File findPreferencesFile(boolean superPortable,
      Environment environment) {
    // Si nos estamos ejecutando dentro de docker, entonces el directorio de
    // preferencias está fijado para que el usuario lo pueda mapear con un volumen
    // al arrancar
    if (DataLoaderService.isRunningInsideDocker(environment)) {
      return getDockerPreferencesPath();
    } else {
      return new File(
          String.join(File.separator, System.getProperty(superPortable ? "user.dir" : "user.home"), ".librarian", "preferences.properties"));
    }
  }

  private static File getDockerPreferencesPath() {
    return getDockerBasePath().resolve("preferences.properties")
        .toFile();
  }

  public static Path getDockerBasePath() {
    return Path.of("/librarian");
  }

  public Optional<LocalDate> getFechaBase() {
    LocalDate fechaBase = null;
    final String fechaBaseString = preferences.getProperty("fecha.base");
    if (fechaBaseString != null) {
      try {
        fechaBase = LocalDate.parse(fechaBaseString, FORMATTER);
      } catch (Exception e) {
        log.error("Error parseando fecha base. el formato es DateTimeFormatter.ISO_LOCAL_DATE: {}", e.getMessage());
        log.trace(ERROR_DETALLADO, e);
      }
    }
    return Optional.ofNullable(fechaBase);
  }

  public void setFechaBase(LocalDate fechaBase) {
    writeLock.lock();
    try {
      preferences.setProperty("fecha.base", FORMATTER.format(fechaBase));
      guardarPreferencias();
    } finally {
      writeLock.unlock();
    }
  }

  public boolean checkIdiomaFavorito(String nombre) {
    readLock.lock();
    try {
      return idiomasPreferidos.contains(nombre);
    } finally {
      readLock.unlock();
    }
  }

  public boolean checkAutorFavorito(List<String> autores) {
    return autores.stream()
        .map(String::trim)
        .anyMatch(this::checkAutorFavorito);
  }

  public boolean checkAutorFavorito(String nombre) {
    readLock.lock();
    try {
      return autoresPreferidos.contains(nombre);
    } finally {
      readLock.unlock();
    }
  }

  public boolean checkGeneroFavorito(List<String> generos) {
    return generos.stream()
        .map(String::trim)
        .anyMatch(this::checkGeneroFavorito);
  }

  public boolean checkGeneroFavorito(String nombre) {
    readLock.lock();
    try {
      return generosPreferidos.contains(nombre);
    } finally {
      readLock.unlock();
    }
  }

  public boolean canAplyAutoresFavoritos() {
    readLock.lock();
    try {
      return !autoresPreferidos.isEmpty();
    } finally {
      readLock.unlock();
    }
  }

  public boolean canAplyIdiomasFavoritos() {
    readLock.lock();
    try {
      return !idiomasPreferidos.isEmpty();
    } finally {
      readLock.unlock();
    }
  }

  public boolean canAplyGenerosFavoritos() {
    readLock.lock();
    try {
      return !generosPreferidos.isEmpty();
    } finally {
      readLock.unlock();
    }
  }

  public boolean skipVersionCheck() {
    readLock.lock();
    try {
      final String property = preferences.getProperty(SKIP_VERSION_CHECK_KEY);
      return Boolean.parseBoolean(property);
    } finally {
      readLock.unlock();
    }
  }

  public boolean thumbnailsInMain() {
    readLock.lock();
    try {
      final String property = preferences.getProperty(THUMBNAILS_IN_MAIN_KEY);
      return Boolean.parseBoolean(property);
    } finally {
      readLock.unlock();
    }
  }

  public boolean eplReloadEnabled() {
    readLock.lock();
    try {
      final String property = preferences.getProperty(CAN_RELOAD_FROM_EPL);
      return Boolean.parseBoolean(property) || isReloadEPLEnabled();
    } finally {
      readLock.unlock();
    }
  }

  public ValoresPorDefecto getValoresPorDefecto() {
    readLock.lock();
    try {
      return new ValoresPorDefecto(idiomasPreferidosMarcado, autoresPreferidosMarcado, generosPreferidosMarcado, descartadosOcultosMarcado,
          soloNoEnPropiedadMarcado);
    } finally {
      readLock.unlock();
    }
  }
}
