package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests unitaris de {@link VersionService}.
 */
class VersionServiceTest {

  @Test
  void extraeVersion_readmeAmbDiversesVersions_retornaLaPrimera() {
    String readme = "# EPL Librarian\n\n## Versiones\n* Release 1.17.44: Correcciones\n* Release 1.17.43: Anterior\n";

    assertThat(VersionService.extraeVersion(readme)).as("S'ha de retornar la primera versió publicada")
        .isEqualTo("1.17.44");
  }

  @Test
  void extraeVersion_etiquetaAlPrincipi_retornaVersio() {
    assertThat(VersionService.extraeVersion("* Release 2.0.0: Primera línia")).as("L'etiqueta al principi del text s'ha de detectar")
        .isEqualTo("2.0.0");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "Sense etiqueta de versió", "* Release 1.0.0 sense dos punts" })
  void extraeVersion_formatIncorrecte_retornaNul(String readme) {
    assertThat(VersionService.extraeVersion(readme)).as("Sense el format esperat no hi ha versió")
        .isNull();
  }

  @Test
  void postConstruct_comprovacioDesactivada_noObteVersio() {
    PreferencesService preferencesService = mock(PreferencesService.class);
    when(preferencesService.skipVersionCheck()).thenReturn(true);
    VersionService versionService = new VersionService(preferencesService);

    versionService.postConstruct();

    assertThat(versionService.getLatestVersion()).as("Amb la comprovació desactivada no s'ha d'obtenir cap versió")
        .isNull();
  }
}
