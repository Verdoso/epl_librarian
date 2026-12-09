package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests unitarios de {@link VersionService}.
 */
class VersionServiceTest {

  @Test
  void extraeVersion_readmeConVariasVersiones_devuelveLaPrimera() {
    String readme = "# EPL Librarian\n\n## Versiones\n* Release 1.17.44: Correcciones\n* Release 1.17.43: Anterior\n";

    assertThat(VersionService.extraeVersion(readme)).as("Se debe devolver la primera versión publicada")
        .isEqualTo("1.17.44");
  }

  @Test
  void extraeVersion_etiquetaAlPrincipio_devuelveVersion() {
    assertThat(VersionService.extraeVersion("* Release 2.0.0: Primera línea")).as("La etiqueta al principio del texto se debe detectar")
        .isEqualTo("2.0.0");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "Sin etiqueta de versión", "* Release 1.0.0 sin dos puntos" })
  void extraeVersion_formatoIncorrecto_devuelveNulo(String readme) {
    assertThat(VersionService.extraeVersion(readme)).as("Sin el formato esperado no hay versión")
        .isNull();
  }

  @Test
  void postConstruct_comprobacionDesactivada_noObtieneVersion() {
    PreferencesService preferencesService = mock(PreferencesService.class);
    when(preferencesService.skipVersionCheck()).thenReturn(true);
    VersionService versionService = new VersionService(preferencesService);

    versionService.postConstruct();

    assertThat(versionService.getLatestVersion()).as("Con la comprobación desactivada no se debe obtener ninguna versión")
        .isNull();
  }
}
