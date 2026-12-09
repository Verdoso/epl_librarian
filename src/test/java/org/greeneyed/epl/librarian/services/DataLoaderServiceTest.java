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
 * Tests unitarios de la lógica de carga de datos de {@link DataLoaderService}.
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

  private static UpdateSpec especificacion(LocalDateTime fecha,
      boolean newData) {
    return new UpdateSpec(fecha, List.of(new LibroCSV()), newData);
  }

  @Test
  void loadData_backupReciente_usaBackupSinDescargar() throws IOException {
    UpdateSpec backup = especificacion(LocalDateTime.now()
        .minusHours(1), false);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);

    boolean newData = dataLoaderService.loadData();

    assertThat(newData).as("Los datos del backup no son nuevos")
        .isFalse();
    verify(bibliotecaService).update(backup);
    verify(eplCSVProcessor, never()).updateFromEPL();
  }

  @Test
  void loadData_backupAntiguo_descargaVersionNueva() throws IOException {
    UpdateSpec backup = especificacion(LocalDateTime.now()
        .minusHours(48), false);
    UpdateSpec descarga = especificacion(LocalDateTime.now(), true);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(descarga);

    boolean newData = dataLoaderService.loadData();

    assertThat(newData).as("Los datos descargados son nuevos")
        .isTrue();
    verify(bibliotecaService).update(descarga);
  }

  @Test
  void loadData_backupAntiguoYDescargaFallida_usaBackup() throws IOException {
    UpdateSpec backup = especificacion(LocalDateTime.now()
        .minusHours(48), false);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(UpdateSpec.NO_SPEC);

    dataLoaderService.loadData();

    verify(bibliotecaService).update(backup);
  }

  @Test
  void loadData_backupAntiguoSinActualizacionAutomatica_noDescarga() throws IOException {
    dataLoaderService.setActualizacionAutomatica(false);
    UpdateSpec backup = especificacion(LocalDateTime.now()
        .minusHours(48), false);
    when(eplCSVProcessor.processBackup()).thenReturn(backup);

    dataLoaderService.loadData();

    verify(eplCSVProcessor, never()).updateFromEPL();
    verify(bibliotecaService).update(backup);
  }

  @Test
  void loadData_sinBackup_descargaDeEPL() throws IOException {
    UpdateSpec descarga = especificacion(LocalDateTime.now(), true);
    when(eplCSVProcessor.processBackup()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(descarga);

    assertThat(dataLoaderService.loadData()).as("Los datos descargados son nuevos")
        .isTrue();
    verify(bibliotecaService).update(descarga);
    verify(eplCSVProcessor, never()).updateFromEPLManual();
  }

  @Test
  void loadData_sinBackupYDescargaDeshabilitada_usaDescargaManual() throws IOException {
    dataLoaderService.setDescargarDeEPL(false);
    UpdateSpec manual = especificacion(LocalDateTime.now(), true);
    when(eplCSVProcessor.processBackup()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPLManual()).thenReturn(manual);

    dataLoaderService.loadData();

    verify(eplCSVProcessor, never()).updateFromEPL();
    verify(bibliotecaService).update(manual);
  }

  @Test
  void loadData_sinNingunaFuenteDeDatos_lanzaIOExceptionSinTocarBiblioteca() {
    when(eplCSVProcessor.processBackup()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPL()).thenReturn(UpdateSpec.NO_SPEC);
    when(eplCSVProcessor.updateFromEPLManual()).thenReturn(UpdateSpec.NO_SPEC);

    assertThatThrownBy(dataLoaderService::loadData).as("Sin datos no se debe arrancar")
        .isInstanceOf(IOException.class);
    verifyNoInteractions(bibliotecaService);
  }

  @Test
  void run_errorInesperado_registraErrorSinPropagar() {
    Environment environment = mock(Environment.class);
    dataLoaderService.setEnvironment(environment);
    when(eplCSVProcessor.processBackup()).thenThrow(new IllegalStateException("Error inesperado"));

    assertThatCode(() -> dataLoaderService.run(mock(ApplicationArguments.class))).as("Un error inesperado no debe detener la aplicación")
        .doesNotThrowAnyException();
  }

  @Test
  void run_perfilTest_noCargaDatos() throws Exception {
    Environment environment = mock(Environment.class);
    when(environment.acceptsProfiles(any(Profiles.class))).thenReturn(true);
    dataLoaderService.setEnvironment(environment);

    dataLoaderService.run(mock(ApplicationArguments.class));

    verifyNoInteractions(eplCSVProcessor, bibliotecaService);
  }
}
