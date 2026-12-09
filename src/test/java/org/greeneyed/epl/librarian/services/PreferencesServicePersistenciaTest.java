package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.greeneyed.epl.librarian.controller.PreferencesAPIController.ValoresPorDefecto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.Environment;

/**
 * Tests unitarios de la persistencia y lectura de preferencias de
 * {@link PreferencesService}. Cada test trabaja en un directorio temporal en
 * modo superportable para no tocar las preferencias reales del usuario.
 */
class PreferencesServicePersistenciaTest {

  private static final String USER_DIR = "user.dir";

  @TempDir
  Path directorioTemporal;

  private String userDirOriginal;

  @BeforeEach
  void setUp() {
    userDirOriginal = System.getProperty(USER_DIR);
    System.setProperty(USER_DIR, directorioTemporal.toString());
  }

  @AfterEach
  void tearDown() {
    System.setProperty(USER_DIR, userDirOriginal);
  }

  private PreferencesService creaServicioInicializado() throws IOException {
    PreferencesService servicio = new PreferencesService();
    servicio.setEnvironment(mock(Environment.class));
    servicio.setSuperPortable(true);
    servicio.postConstruct();
    return servicio;
  }

  private File ficheroPreferencias() {
    return directorioTemporal.resolve(".librarian")
        .resolve("preferences.properties")
        .toFile();
  }

  @Test
  void postConstruct_ficheroInexistente_creaFicheroPreferencias() throws IOException {
    creaServicioInicializado();

    assertThat(ficheroPreferencias()).as("Se debería haber creado el fichero de preferencias")
        .isFile();
  }

  @Test
  void actualizarAutoresPreferidos_anadirYEliminar_persisteYRecarga() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    servicio.actualizarAutoresPreferidos(Set.of("Autor A", "Autor B"), null);
    servicio.actualizarAutoresPreferidos(Set.of("Autor C"), Set.of("Autor A"));

    assertThat(creaServicioInicializado().getAutoresPreferidos()).as("Los autores preferidos se deben recuperar del fichero")
        .containsExactlyInAnyOrder("Autor B", "Autor C");
  }

  @Test
  void actualizarIdiomasYGenerosPreferidos_valoresNuevos_persisteYRecarga() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    servicio.actualizarIdiomasPreferidos(Set.of("Catalán", "Español"), Set.of("Español"));
    servicio.actualizarGenerosPreferidos(Set.of("Humor"), null);

    PreferencesService recargado = creaServicioInicializado();
    assertThat(recargado.getIdiomasPreferidos()).as("Los idiomas preferidos se deben recuperar")
        .containsExactly("Catalán");
    assertThat(recargado.getGenerosPreferidos()).as("Los géneros preferidos se deben recuperar")
        .containsExactly("Humor");
  }

  @Test
  void setDescarte_descartarYRecuperar_persisteSoloDescartados() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    servicio.setDescarte(5, true);
    servicio.setDescarte(7, true);
    servicio.setDescarte(5, false);

    assertThat(creaServicioInicializado().getDescartadosOcultos()).as("Solo se deben recuperar los libros que siguen descartados")
        .containsExactly(7);
  }

  @Test
  void actualizarMarcados_valoresCiertoYNulo_persisteValoresPorDefecto() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    servicio.actualizarIdiomasPreferidosMarcado(Boolean.TRUE);
    servicio.actualizarAutoresPreferidosMarcado(Boolean.TRUE);
    servicio.actualizarGenerosPreferidosMarcado(Boolean.FALSE);
    servicio.actualizarDescartadosOcultosMarcado(Boolean.TRUE);
    servicio.actualizarSoloNoEnPropiedadMarcado(Boolean.TRUE);
    servicio.actualizarAutoresPreferidosMarcado(null);

    ValoresPorDefecto valores = creaServicioInicializado().getValoresPorDefecto();
    assertThat(valores.getIdiomasPreferidosMarcado()).as("Idiomas marcados")
        .isTrue();
    assertThat(valores.getAutoresPreferidosMarcado()).as("Un valor nulo se elimina y se recarga como falso")
        .isFalse();
    assertThat(valores.getGenerosPreferidosMarcado()).as("Géneros marcados")
        .isFalse();
    assertThat(valores.getDescartadosOcultosMarcado()).as("Descartados ocultos marcados")
        .isTrue();
    assertThat(valores.getSoloNoEnPropiedadMarcado()).as("Solo no en propiedad marcado")
        .isTrue();
  }

  @Test
  void postConstruct_ficheroIso88591ConAcentos_leeValoresCorrectamente() throws IOException {
    Path fichero = Files.createDirectories(directorioTemporal.resolve(".librarian"))
        .resolve("preferences.properties");
    Files.write(fichero, (PreferencesService.IDIOMAS_PREFERIDOS_KEY + "=Catalán,Español\n").getBytes(StandardCharsets.ISO_8859_1));

    assertThat(creaServicioInicializado().getIdiomasPreferidos()).as("Los acentos se deben leer con la codificación con la que se escriben")
        .containsExactlyInAnyOrder("Catalán", "Español");
  }

  @Test
  void actualizarMarcado_mismoValor_noReescribeFichero() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    servicio.actualizarAutoresPreferidosMarcado(Boolean.TRUE);
    Files.delete(ficheroPreferencias().toPath());

    servicio.actualizarAutoresPreferidosMarcado(Boolean.TRUE);

    assertThat(ficheroPreferencias()).as("Si el valor no cambia no se debe escribir el fichero")
        .doesNotExist();
    servicio.actualizarAutoresPreferidosMarcado(Boolean.FALSE);
    assertThat(ficheroPreferencias()).as("Si el valor cambia se debe escribir el fichero")
        .isFile();
  }

  @Test
  void setFechaBase_fechaValida_persisteYRecupera() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    LocalDate fecha = LocalDate.of(2023, 5, 17);

    servicio.setFechaBase(fecha);

    assertThat(creaServicioInicializado().getFechaBase()).as("La fecha base se debe recuperar del fichero")
        .contains(fecha);
  }

  @Test
  void getFechaBase_formatoIncorrecto_devuelveVacio() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    servicio.getPreferences()
        .setProperty("fecha.base", "17/05/2023");

    assertThat(servicio.getFechaBase()).as("Una fecha con formato incorrecto se debe ignorar")
        .isEmpty();
  }

  @Test
  void cargarPreferencias_descartadosConValorNoNumerico_ignoraLista() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    servicio.getPreferences()
        .setProperty(PreferencesService.DESCARTADOS_OCULTOS_KEY, "1,x,3");

    servicio.cargarPreferencias();

    assertThat(servicio.getDescartadosOcultos()).as("Una lista con valores no numéricos se debe ignorar entera")
        .isEmpty();
  }

  @Test
  void cargarPreferencias_valoresConElementosVacios_ignoraElementosVacios() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    servicio.getPreferences()
        .setProperty(PreferencesService.AUTORES_PREFERIDOS_KEY, "A,,B, ");

    servicio.cargarPreferencias();

    assertThat(servicio.getAutoresPreferidos()).as("Los elementos en blanco se deben ignorar")
        .containsExactlyInAnyOrder("A", "B");
  }

  @Test
  void checkFavoritos_listaConEspacios_comparaNombresRecortados() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    servicio.actualizarAutoresPreferidos(Set.of("Autor A"), null);
    servicio.actualizarGenerosPreferidos(Set.of("Humor"), null);
    servicio.actualizarIdiomasPreferidos(Set.of("Catalán"), null);

    assertThat(servicio.checkAutorFavorito(List.of(" Autor A ", "Otro"))).as("Autor favorito dentro de la lista")
        .isTrue();
    assertThat(servicio.checkAutorFavorito(List.of("Otro"))).as("Ningún autor favorito")
        .isFalse();
    assertThat(servicio.checkGeneroFavorito(List.of("Humor "))).as("Género favorito dentro de la lista")
        .isTrue();
    assertThat(servicio.checkIdiomaFavorito("Catalán")).as("Idioma favorito")
        .isTrue();
  }

  @Test
  void getPreferidos_conjuntoDevuelto_esCopiaInmutable() throws IOException {
    PreferencesService servicio = creaServicioInicializado();
    servicio.actualizarAutoresPreferidos(Set.of("A"), null);
    Set<String> copia = servicio.getAutoresPreferidos();

    servicio.actualizarAutoresPreferidos(Set.of("B"), null);

    assertThat(copia).as("La copia no debe reflejar cambios posteriores")
        .containsExactly("A");
    assertThatThrownBy(() -> copia.add("C")).as("La copia no se debe poder modificar")
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> servicio.getDescartadosOcultos()
        .add(1)).as("Los descartados devueltos no se deben poder modificar")
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void canAply_segunPreferidos_devuelveSiHayPreferidos() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    assertThat(servicio.canAplyAutoresFavoritos()).as("Sin autores preferidos")
        .isFalse();
    assertThat(servicio.canAplyIdiomasFavoritos()).as("Sin idiomas preferidos")
        .isFalse();
    assertThat(servicio.canAplyGenerosFavoritos()).as("Sin géneros preferidos")
        .isFalse();

    servicio.actualizarAutoresPreferidos(Set.of("A"), null);
    servicio.actualizarIdiomasPreferidos(Set.of("I"), null);
    servicio.actualizarGenerosPreferidos(Set.of("G"), null);

    assertThat(servicio.canAplyAutoresFavoritos()).as("Con autores preferidos")
        .isTrue();
    assertThat(servicio.canAplyIdiomasFavoritos()).as("Con idiomas preferidos")
        .isTrue();
    assertThat(servicio.canAplyGenerosFavoritos()).as("Con géneros preferidos")
        .isTrue();
  }

  @Test
  void opcionesBooleanas_segunPropiedades_devuelveValorConfigurado() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    assertThat(servicio.isUpdatingCalibre()).as("Actualización de Calibre por defecto")
        .isFalse();
    assertThat(servicio.skipVersionCheck()).as("Comprobación de versión por defecto")
        .isFalse();
    assertThat(servicio.thumbnailsInMain()).as("Miniaturas por defecto")
        .isFalse();
    assertThat(servicio.eplReloadEnabled()).as("Recarga de EPL por defecto")
        .isFalse();

    servicio.getPreferences()
        .setProperty(PreferencesService.CALIBRE_UPDATING_KEY, "true");
    servicio.getPreferences()
        .setProperty(PreferencesService.SKIP_VERSION_CHECK_KEY, "TRUE");
    servicio.getPreferences()
        .setProperty(PreferencesService.THUMBNAILS_IN_MAIN_KEY, "true");

    assertThat(servicio.isUpdatingCalibre()).as("Actualización de Calibre activada")
        .isTrue();
    assertThat(servicio.skipVersionCheck()).as("Comprobación de versión desactivada")
        .isTrue();
    assertThat(servicio.thumbnailsInMain()).as("Miniaturas activadas")
        .isTrue();
  }

  @Test
  void eplReloadEnabled_porPropiedadOPorConfiguracion_devuelveCierto() throws IOException {
    PreferencesService porPropiedad = creaServicioInicializado();
    porPropiedad.getPreferences()
        .setProperty(PreferencesService.CAN_RELOAD_FROM_EPL, "true");
    PreferencesService porConfiguracion = creaServicioInicializado();
    porConfiguracion.setReloadEPLEnabled(true);

    assertThat(porPropiedad.eplReloadEnabled()).as("Recarga activada por preferencia")
        .isTrue();
    assertThat(porConfiguracion.eplReloadEnabled()).as("Recarga activada por configuración")
        .isTrue();
  }

  @Test
  void getBDDCalibre_directorioConMetadata_devuelveFichero() throws IOException {
    Path calibreHome = Files.createDirectory(directorioTemporal.resolve("calibre"));
    Path metadata = Files.createFile(calibreHome.resolve("metadata.db"));
    PreferencesService servicio = creaServicioInicializado();
    servicio.getPreferences()
        .setProperty(PreferencesService.CALIBRE_HOME_KEY, calibreHome.toString());

    assertThat(servicio.getBDDCalibre()).as("Se debe encontrar la base de datos de Calibre")
        .contains(metadata.toFile());
  }

  @Test
  void getBDDCalibre_directorioSinMetadata_devuelveVacio() throws IOException {
    Path calibreHome = Files.createDirectory(directorioTemporal.resolve("calibre"));
    PreferencesService servicio = creaServicioInicializado();
    servicio.getPreferences()
        .setProperty(PreferencesService.CALIBRE_HOME_KEY, calibreHome.toString());

    assertThat(servicio.getBDDCalibre()).as("Sin metadata.db no hay integración")
        .isEmpty();
  }

  @Test
  void getBDDCalibre_directorioInexistenteOSinConfigurar_devuelveVacio() throws IOException {
    PreferencesService servicio = creaServicioInicializado();

    assertThat(servicio.getBDDCalibre()).as("Sin configuración no hay integración")
        .isEmpty();

    servicio.getPreferences()
        .setProperty(PreferencesService.CALIBRE_HOME_KEY, directorioTemporal.resolve("inexistente")
            .toString());
    assertThat(servicio.getBDDCalibre()).as("Con un directorio inexistente no hay integración")
        .isEmpty();
  }
}
