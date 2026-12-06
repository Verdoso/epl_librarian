package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import org.greeneyed.epl.librarian.services.EplCSVProcessor.LibroCSV;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Tests unitaris de la lògica de càrrega de dades de {@link DataLoaderService}.
 */
@ExtendWith(MockitoExtension.class)
class DataLoaderServiceTest {

  @Mock
  private EplCSVProcessor eplCSVProcessor;

  @Mock
  private BibliotecaService bibliotecaService;

  private DataLoaderService dataLoaderService;

  @BeforeEach
  void setUp() {
    dataLoaderService = new DataLoaderService(eplCSVProcessor, bibliotecaService);
    dataLoaderService.setDescargarDeEPL(true);
    dataLoaderService.setActualizacionAutomatica(true);
    dataLoaderService.setAntiguedadMaxima(24);
  }

  private static UpdateSpec especificacio(LocalDateTime fecha,
      boolean newData) {
    return new UpdateSpec(fecha, List.of(new LibroCSV()), newData);
  }

  @Test
  void loadData_backupRecent_usaBackupSenseDescarregar() throws IOException {
    UpdateSpec backup = especificacio(LocalDateTime.now()
        .minusHours(1), false);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);

    boolean newData = dataLoaderService.loadData();

    assertThat(newData).as("Les dades del backup no són noves")
        .isFalse();
    verify(bibliotecaService).update(backup);
    verify(eplCSVProcessor, never()).updateFromEPL();
  }

  @Test
  void loadData_backupAntic_descarregaVersioNova() throws IOException {
    UpdateSpec backup = especificacio(LocalDateTime.now()
        .minusHours(48), false);
    UpdateSpec descarrega = especificacio(LocalDateTime.now(), true);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(descarrega);

    boolean newData = dataLoaderService.loadData();

    assertThat(newData).as("Les dades descarregades són noves")
        .isTrue();
    verify(bibliotecaService).update(descarrega);
  }

  @Test
  void loadData_backupAnticIDescarregaFallida_usaBackup() throws IOException {
    UpdateSpec backup = especificacio(LocalDateTime.now()
        .minusHours(48), false);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(UpdateSpec.NO_SPEC);

    dataLoaderService.loadData();

    verify(bibliotecaService).update(backup);
  }

  @Test
  void loadData_backupAnticSenseActualitzacioAutomatica_noDescarrega() throws IOException {
    dataLoaderService.setActualizacionAutomatica(false);
    UpdateSpec backup = especificacio(LocalDateTime.now()
        .minusHours(48), false);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);

    dataLoaderService.loadData();

    verify(eplCSVProcessor, never()).updateFromEPL();
    verify(bibliotecaService).update(backup);
  }

  @Test
  void loadData_senseBackup_descarregaDEPL() throws IOException {
    UpdateSpec descarrega = especificacio(LocalDateTime.now(), true);
    when(eplCSVProcessor.processBackup()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(descarrega);

    assertThat(dataLoaderService.loadData()).as("Les dades descarregades són noves")
        .isTrue();
    verify(bibliotecaService).update(descarrega);
    verify(eplCSVProcessor, never()).updateFromEPLManual();
  }

  @Test
  void loadData_senseBackupIDescarregaDeshabilitada_usaDescarregaManual() throws IOException {
    dataLoaderService.setDescargarDeEPL(false);
    UpdateSpec manual = especificacio(LocalDateTime.now(), true);
    when(eplCSVProcessor.processBackup()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPLManual()).thenReturn(manual);

    dataLoaderService.loadData();

    verify(eplCSVProcessor, never()).updateFromEPL();
    verify(bibliotecaService).update(manual);
  }

  @Test
  void loadData_senseCapFontDeDades_llancaIOExceptionSenseTocarBiblioteca() {
    when(eplCSVProcessor.processBackup()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPLManual()).thenReturn(UpdateSpec.NO_SPEC);

    assertThatThrownBy(dataLoaderService::loadData).as("Sense dades no s'ha d'arrencar")
        .isInstanceOf(IOException.class);
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void run_errorInesperat_registraErrorSensePropagar() {
    Environment environment = mock(Environment.class);
    dataLoaderService.setEnvironment(environment);
    when(eplCSVProcessor.processBackup()).thenThrow(new IllegalStateException("Error inesperat"));

    assertThatCode(() -> dataLoaderService.run(mock(ApplicationArguments.class))).as("Un error inesperat no ha d'aturar l'aplicació")
        .doesNotThrowAnyException();
  }

  @Test
  void run_perfilTest_noCarregaDades() throws Exception {
    Environment environment = mock(Environment.class);
    when(environment.acceptsProfiles(any(Profiles.class))).thenReturn(true);
    dataLoaderService.setEnvironment(environment);

    dataLoaderService.run(mock(ApplicationArguments.class));

    verifyNoInteractions(eplCSVProcessor, bibliotecaService);
  }
}
