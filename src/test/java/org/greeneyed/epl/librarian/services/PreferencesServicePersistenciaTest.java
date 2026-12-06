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
 * Tests unitaris de la persistència i lectura de preferències de
 * {@link PreferencesService}. Cada test treballa en un directori temporal en
 * mode superportable per no tocar les preferències reals de l'usuari.
 */
class PreferencesServicePersistenciaTest {

  private static final String USER_DIR = "user.dir";

  @TempDir
  Path directoriTemporal;

  private String userDirOriginal;

  @BeforeEach
  void setUp() {
    userDirOriginal = System.getProperty(USER_DIR);
    System.setProperty(USER_DIR, directoriTemporal.toString());
  }

  @AfterEach
  void tearDown() {
    System.setProperty(USER_DIR, userDirOriginal);
  }

  private PreferencesService creaServeiInicialitzat() throws IOException {
    PreferencesService servei = new PreferencesService();
    servei.setEnvironment(mock(Environment.class));
    servei.setSuperPortable(true);
    servei.postConstruct();
    return servei;
  }

  private File fitxerPreferencies() {
    return directoriTemporal.resolve(".librarian")
        .resolve("preferences.properties")
        .toFile();
  }

  @Test
  void postConstruct_fitxerInexistent_creaFitxerPreferencies() throws IOException {
    creaServeiInicialitzat();

    assertThat(fitxerPreferencies()).as("S'hauria d'haver creat el fitxer de preferències")
        .isFile();
  }

  @Test
  void actualizarAutoresPreferidos_afegirIEliminar_persisteixIRecarrega() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    servei.actualizarAutoresPreferidos(Set.of("Autor A", "Autor B"), null);
    servei.actualizarAutoresPreferidos(Set.of("Autor C"), Set.of("Autor A"));

    assertThat(creaServeiInicialitzat().getAutoresPreferidos()).as("Els autors preferits s'han de recuperar del fitxer")
        .containsExactlyInAnyOrder("Autor B", "Autor C");
  }

  @Test
  void actualizarIdiomasYGenerosPreferidos_valorsNous_persisteixIRecarrega() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    servei.actualizarIdiomasPreferidos(Set.of("Catalán", "Español"), Set.of("Español"));
    servei.actualizarGenerosPreferidos(Set.of("Humor"), null);

    PreferencesService recarregat = creaServeiInicialitzat();
    assertThat(recarregat.getIdiomasPreferidos()).as("Els idiomes preferits s'han de recuperar")
        .containsExactly("Catalán");
    assertThat(recarregat.getGenerosPreferidos()).as("Els gèneres preferits s'han de recuperar")
        .containsExactly("Humor");
  }

  @Test
  void setDescarte_descartarIRecuperar_persisteixNomesDescartats() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    servei.setDescarte(5, true);
    servei.setDescarte(7, true);
    servei.setDescarte(5, false);

    assertThat(creaServeiInicialitzat().getDescartadosOcultos()).as("Només s'han de recuperar els llibres que continuen descartats")
        .containsExactly(7);
  }

  @Test
  void actualizarMarcados_valorsCertINul_persisteixValorsPerDefecte() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    servei.actualizarIdiomasPreferidosMarcado(Boolean.TRUE);
    servei.actualizarAutoresPreferidosMarcado(Boolean.TRUE);
    servei.actualizarGenerosPreferidosMarcado(Boolean.FALSE);
    servei.actualizarDescartadosOcultosMarcado(Boolean.TRUE);
    servei.actualizarSoloNoEnPropiedadMarcado(Boolean.TRUE);
    servei.actualizarAutoresPreferidosMarcado(null);

    ValoresPorDefecto valors = creaServeiInicialitzat().getValoresPorDefecto();
    assertThat(valors.getIdiomasPreferidosMarcado()).as("Idiomes marcats")
        .isTrue();
    assertThat(valors.getAutoresPreferidosMarcado()).as("Un valor nul s'elimina i es recarrega com a fals")
        .isFalse();
    assertThat(valors.getGenerosPreferidosMarcado()).as("Gèneres marcats")
        .isFalse();
    assertThat(valors.getDescartadosOcultosMarcado()).as("Descartats ocults marcats")
        .isTrue();
    assertThat(valors.getSoloNoEnPropiedadMarcado()).as("Només no en propietat marcat")
        .isTrue();
  }

  @Test
  void postConstruct_fitxerIso88591AmbAccents_llegeixValorsCorrectament() throws IOException {
    Path fitxer = Files.createDirectories(directoriTemporal.resolve(".librarian"))
        .resolve("preferences.properties");
    Files.write(fitxer, (PreferencesService.IDIOMAS_PREFERIDOS_KEY + "=Catalán,Español\n").getBytes(StandardCharsets.ISO_8859_1));

    assertThat(creaServeiInicialitzat().getIdiomasPreferidos()).as("Els accents s'han de llegir amb la codificació amb què s'escriuen")
        .containsExactlyInAnyOrder("Catalán", "Español");
  }

  @Test
  void actualizarMarcado_mateixValor_noReescriuFitxer() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    servei.actualizarAutoresPreferidosMarcado(Boolean.TRUE);
    Files.delete(fitxerPreferencies().toPath());

    servei.actualizarAutoresPreferidosMarcado(Boolean.TRUE);

    assertThat(fitxerPreferencies()).as("Si el valor no canvia no s'ha d'escriure el fitxer")
        .doesNotExist();
    servei.actualizarAutoresPreferidosMarcado(Boolean.FALSE);
    assertThat(fitxerPreferencies()).as("Si el valor canvia s'ha d'escriure el fitxer")
        .isFile();
  }

  @Test
  void setFechaBase_dataValida_persisteixIRecupera() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    LocalDate data = LocalDate.of(2023, 5, 17);

    servei.setFechaBase(data);

    assertThat(creaServeiInicialitzat().getFechaBase()).as("La data base s'ha de recuperar del fitxer")
        .contains(data);
  }

  @Test
  void getFechaBase_formatIncorrecte_retornaBuit() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    servei.getPreferences()
        .setProperty("fecha.base", "17/05/2023");

    assertThat(servei.getFechaBase()).as("Una data amb format incorrecte s'ha d'ignorar")
        .isEmpty();
  }

  @Test
  void cargarPreferencias_descartatsAmbValorNoNumeric_ignoraLlista() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    servei.getPreferences()
        .setProperty(PreferencesService.DESCARTADOS_OCULTOS_KEY, "1,x,3");

    servei.cargarPreferencias();

    assertThat(servei.getDescartadosOcultos()).as("Una llista amb valors no numèrics s'ha d'ignorar sencera")
        .isEmpty();
  }

  @Test
  void cargarPreferencias_valorsAmbElementsBuits_ignoraElementsBuits() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    servei.getPreferences()
        .setProperty(PreferencesService.AUTORES_PREFERIDOS_KEY, "A,,B, ");

    servei.cargarPreferencias();

    assertThat(servei.getAutoresPreferidos()).as("Els elements en blanc s'han d'ignorar")
        .containsExactlyInAnyOrder("A", "B");
  }

  @Test
  void checkFavoritos_llistaAmbEspais_comparaNomsRetallats() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    servei.actualizarAutoresPreferidos(Set.of("Autor A"), null);
    servei.actualizarGenerosPreferidos(Set.of("Humor"), null);
    servei.actualizarIdiomasPreferidos(Set.of("Catalán"), null);

    assertThat(servei.checkAutorFavorito(List.of(" Autor A ", "Altre"))).as("Autor favorit dins la llista")
        .isTrue();
    assertThat(servei.checkAutorFavorito(List.of("Altre"))).as("Cap autor favorit")
        .isFalse();
    assertThat(servei.checkGeneroFavorito(List.of("Humor "))).as("Gènere favorit dins la llista")
        .isTrue();
    assertThat(servei.checkIdiomaFavorito("Catalán")).as("Idioma favorit")
        .isTrue();
  }

  @Test
  void getPreferits_conjuntRetornat_esCopiaImmutable() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();
    servei.actualizarAutoresPreferidos(Set.of("A"), null);
    Set<String> copia = servei.getAutoresPreferidos();

    servei.actualizarAutoresPreferidos(Set.of("B"), null);

    assertThat(copia).as("La còpia no ha de reflectir canvis posteriors")
        .containsExactly("A");
    assertThatThrownBy(() -> copia.add("C"))
        .as("La còpia no s'ha de poder modificar")
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> servei.getDescartadosOcultos()
        .add(1))
        .as("Els descartats retornats no s'han de poder modificar")
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void canAply_segonsPreferits_retornaSiHiHaPreferits() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    assertThat(servei.canAplyAutoresFavoritos()).as("Sense autors preferits")
        .isFalse();
    assertThat(servei.canAplyIdiomasFavoritos()).as("Sense idiomes preferits")
        .isFalse();
    assertThat(servei.canAplyGenerosFavoritos()).as("Sense gèneres preferits")
        .isFalse();

    servei.actualizarAutoresPreferidos(Set.of("A"), null);
    servei.actualizarIdiomasPreferidos(Set.of("I"), null);
    servei.actualizarGenerosPreferidos(Set.of("G"), null);

    assertThat(servei.canAplyAutoresFavoritos()).as("Amb autors preferits")
        .isTrue();
    assertThat(servei.canAplyIdiomasFavoritos()).as("Amb idiomes preferits")
        .isTrue();
    assertThat(servei.canAplyGenerosFavoritos()).as("Amb gèneres preferits")
        .isTrue();
  }

  @Test
  void opcionsBooleanes_segonsPropietats_retornaValorConfigurat() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    assertThat(servei.isUpdatingCalibre()).as("Actualització de Calibre per defecte")
        .isFalse();
    assertThat(servei.skipVersionCheck()).as("Comprovació de versió per defecte")
        .isFalse();
    assertThat(servei.thumbnailsInMain()).as("Miniatures per defecte")
        .isFalse();
    assertThat(servei.eplReloadEnabled()).as("Recàrrega d'EPL per defecte")
        .isFalse();

    servei.getPreferences()
        .setProperty(PreferencesService.CALIBRE_UPDATING_KEY, "true");
    servei.getPreferences()
        .setProperty(PreferencesService.SKIP_VERSION_CHECK_KEY, "TRUE");
    servei.getPreferences()
        .setProperty(PreferencesService.THUMBNAILS_IN_MAIN_KEY, "true");

    assertThat(servei.isUpdatingCalibre()).as("Actualització de Calibre activada")
        .isTrue();
    assertThat(servei.skipVersionCheck()).as("Comprovació de versió desactivada")
        .isTrue();
    assertThat(servei.thumbnailsInMain()).as("Miniatures activades")
        .isTrue();
  }

  @Test
  void eplReloadEnabled_perPropietatOPerConfiguracio_retornaCert() throws IOException {
    PreferencesService perPropietat = creaServeiInicialitzat();
    perPropietat.getPreferences()
        .setProperty(PreferencesService.CAN_RELOAD_FROM_EPL, "true");
    PreferencesService perConfiguracio = creaServeiInicialitzat();
    perConfiguracio.setReloadEPLEnabled(true);

    assertThat(perPropietat.eplReloadEnabled()).as("Recàrrega activada per preferència")
        .isTrue();
    assertThat(perConfiguracio.eplReloadEnabled()).as("Recàrrega activada per configuració")
        .isTrue();
  }

  @Test
  void getBDDCalibre_directoriAmbMetadata_retornaFitxer() throws IOException {
    Path calibreHome = Files.createDirectory(directoriTemporal.resolve("calibre"));
    Path metadata = Files.createFile(calibreHome.resolve("metadata.db"));
    PreferencesService servei = creaServeiInicialitzat();
    servei.getPreferences()
        .setProperty(PreferencesService.CALIBRE_HOME_KEY, calibreHome.toString());

    assertThat(servei.getBDDCalibre()).as("S'ha de trobar la base de dades de Calibre")
        .contains(metadata.toFile());
  }

  @Test
  void getBDDCalibre_directoriSenseMetadata_retornaBuit() throws IOException {
    Path calibreHome = Files.createDirectory(directoriTemporal.resolve("calibre"));
    PreferencesService servei = creaServeiInicialitzat();
    servei.getPreferences()
        .setProperty(PreferencesService.CALIBRE_HOME_KEY, calibreHome.toString());

    assertThat(servei.getBDDCalibre()).as("Sense metadata.db no hi ha integració")
        .isEmpty();
  }

  @Test
  void getBDDCalibre_directoriInexistentOSenseConfigurar_retornaBuit() throws IOException {
    PreferencesService servei = creaServeiInicialitzat();

    assertThat(servei.getBDDCalibre()).as("Sense configuració no hi ha integració")
        .isEmpty();

    servei.getPreferences()
        .setProperty(PreferencesService.CALIBRE_HOME_KEY, directoriTemporal.resolve("inexistent")
            .toString());
    assertThat(servei.getBDDCalibre()).as("Amb un directori inexistent no hi ha integració")
        .isEmpty();
  }
}
