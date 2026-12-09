package org.greeneyed.epl.librarian.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;

import org.greeneyed.epl.librarian.controller.PreferencesAPIController.ValoresPorDefecto;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Tests unitarios de {@link PreferencesAPIController}.
 */
@ExtendWith(MockitoExtension.class)
class PreferencesAPIControllerTest {

  private static final LocalDate FECHA = LocalDate.of(2023, 5, 17);
  private static final long FECHA_MILLIS = FECHA.atStartOfDay(ZoneId.systemDefault())
      .toInstant()
      .toEpochMilli();

  @Mock
  private PreferencesService preferencesService;

  @Mock
  private BibliotecaService bibliotecaService;

  private PreferencesAPIController controller;

  @BeforeEach
  void setUp() {
    controller = new PreferencesAPIController(preferencesService, bibliotecaService);
  }

  @Test
  void valoresPorDefecto_preferenciasCargadas_devuelveValoresDelServicio() {
    ValoresPorDefecto valores = new ValoresPorDefecto(true, false, null, true, false);
    when(preferencesService.getValoresPorDefecto()).thenReturn(valores);

    assertThat(controller.valoresPorDefecto()
        .getBody()).as("Los valores por defecto deben venir del servicio")
        .isSameAs(valores);
  }

  @Test
  void fechaBase_fechaDefinida_devuelveMilisegundosInicioDelDia() {
    when(preferencesService.getFechaBase()).thenReturn(Optional.of(FECHA));

    ResponseEntity<Long> respuesta = controller.fechaBase();

    assertThat(respuesta.getBody()).as("La fecha se debe devolver en milisegundos al inicio del día")
        .isEqualTo(FECHA_MILLIS);
  }

  @Test
  void fechaBase_sinFecha_devuelveOkSinCuerpo() {
    when(preferencesService.getFechaBase()).thenReturn(Optional.empty());

    ResponseEntity<Long> respuesta = controller.fechaBase();

    assertThat(respuesta.getStatusCode()).as("Sin fecha la respuesta es OK")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("Sin fecha no hay cuerpo")
        .isNull();
  }

  @Test
  void guardarFechaBase_milisegundos_guardaFechaLocal() {
    controller.guardarFechaBase(FECHA_MILLIS);

    verify(preferencesService).setFechaBase(FECHA);
  }

  @Test
  void descartarLibro_libroDescartado_actualizaPreferenciasYBiblioteca() {
    controller.descartarLibro(42, true);

    verify(preferencesService).setDescarte(42, true);
    verify(bibliotecaService).setDescarte(42, true);
  }

  @Test
  void guardarAutoresFavoritos_cambios_guardaPreferenciasYDespuesActualizaBiblioteca() {
    Set<String> anadir = Set.of("A");
    Set<String> eliminar = Set.of("B");
    Set<String> resultado = Set.of("A", "C");
    when(preferencesService.getAutoresPreferidos()).thenReturn(resultado);

    ResponseEntity<String> respuesta = controller.guardarAutoresFavoritos(anadir, eliminar);

    InOrder orden = inOrder(preferencesService, bibliotecaService);
    orden.verify(preferencesService)
        .actualizarAutoresPreferidos(anadir, eliminar);
    orden.verify(bibliotecaService)
        .actualizaAutoresPreferidos(resultado);
    assertThat(respuesta.getBody()).as("Cuerpo de la respuesta")
        .isEqualTo("OK");
  }

  @Test
  void guardarIdiomasFavoritos_cambios_guardaPreferenciasYActualizaBiblioteca() {
    Set<String> resultado = Set.of("Catalán");
    when(preferencesService.getIdiomasPreferidos()).thenReturn(resultado);

    controller.guardarIdiomasFavoritos(Set.of("Catalán"), Set.of());

    verify(preferencesService).actualizarIdiomasPreferidos(Set.of("Catalán"), Set.of());
    verify(bibliotecaService).actualizaIdiomasFavoritos(resultado);
  }

  @Test
  void guardarGenerosFavoritos_cambios_guardaPreferenciasYActualizaBiblioteca() {
    Set<String> resultado = Set.of("Humor");
    when(preferencesService.getGenerosPreferidos()).thenReturn(resultado);

    controller.guardarGenerosFavoritos(Set.of("Humor"), Set.of("Drama"));

    verify(preferencesService).actualizarGenerosPreferidos(Set.of("Humor"), Set.of("Drama"));
    verify(bibliotecaService).actualizaGenerosFavoritos(resultado);
  }
}
