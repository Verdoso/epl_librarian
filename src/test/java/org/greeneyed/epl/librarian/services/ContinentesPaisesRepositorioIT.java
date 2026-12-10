package org.greeneyed.epl.librarian.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoContinentes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests de integración de {@link ContinentesPaisesRepositorio} contra una base
 * de datos SQLite en un directorio temporal.
 */
class ContinentesPaisesRepositorioIT {

  private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

  @TempDir
  File directorioDatos;

  private ContinentesPaisesRepositorio repositorio;

  @BeforeEach
  void setUp() {
    PreferencesService preferencesService = mock(PreferencesService.class);
    when(preferencesService.getDirectorioDatos()).thenReturn(directorioDatos);
    repositorio = new ContinentesPaisesRepositorio(new BaseDatosLibrarian(preferencesService));
  }

  @Test
  void leeTodos_sinBaseDeDatos_devuelveVacioSinCrearla() {
    assertThat(repositorio.leeTodos()).as("Sin base de datos no hay continentes")
        .isEmpty();
    assertThat(new File(directorioDatos, BaseDatosLibrarian.NOMBRE_BDD)).as("Leer no debe crear la base de datos")
        .doesNotExist();
  }

  @Test
  void guarda_variosPaises_seLeenIgual() {
    ContinentesPais rusia = new ContinentesPais("Rusia", List.of("Asia", "Europa"), EstadoContinentes.ENCONTRADO, AHORA);
    ContinentesPais sinContinente = new ContinentesPais("Rusa", List.of(), EstadoContinentes.NO_ENCONTRADO, AHORA);

    repositorio.guarda(List.of(rusia, sinContinente));

    assertThat(repositorio.leeTodos()).as("Todos los datos se guardan y se leen")
        .containsOnlyKeys("Rusia", "Rusa")
        .containsEntry("Rusia", rusia)
        .containsEntry("Rusa", sinContinente);
  }

  @Test
  void guarda_paisYaGuardado_loSustituye() {
    repositorio.guarda(List.of(new ContinentesPais("Fiyi", List.of(), EstadoContinentes.NO_ENCONTRADO, AHORA.minusDays(100))));
    ContinentesPais encontrado = new ContinentesPais("Fiyi", List.of("Oceanía"), EstadoContinentes.ENCONTRADO, AHORA);

    repositorio.guarda(List.of(encontrado));

    assertThat(repositorio.leeTodos()
        .get("Fiyi")).as("La nueva búsqueda sustituye a la anterior")
        .isEqualTo(encontrado);
  }
}
