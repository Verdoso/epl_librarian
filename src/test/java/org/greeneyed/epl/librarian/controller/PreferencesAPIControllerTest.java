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
 * Tests unitaris de {@link PreferencesAPIController}.
 */
@ExtendWith(MockitoExtension.class)
class PreferencesAPIControllerTest {

  private static final LocalDate DATA = LocalDate.of(2023, 5, 17);
  private static final long DATA_MILLIS = DATA.atStartOfDay(ZoneId.systemDefault())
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
  void valoresPorDefecto_preferenciesCarregades_retornaValorsDelServei() {
    ValoresPorDefecto valors = new ValoresPorDefecto(true, false, null, true, false);
    when(preferencesService.getValoresPorDefecto()).thenReturn(valors);

    assertThat(controller.valoresPorDefecto()
        .getBody()).as("Els valors per defecte han de venir del servei")
        .isSameAs(valors);
  }

  @Test
  void fechaBase_dataDefinida_retornaMilisegonsIniciDelDia() {
    when(preferencesService.getFechaBase()).thenReturn(Optional.of(DATA));

    ResponseEntity<Long> resposta = controller.fechaBase();

    assertThat(resposta.getBody()).as("La data s'ha de retornar en mil·lisegons a l'inici del dia")
        .isEqualTo(DATA_MILLIS);
  }

  @Test
  void fechaBase_senseData_retornaOkSenseCos() {
    when(preferencesService.getFechaBase()).thenReturn(Optional.empty());

    ResponseEntity<Long> resposta = controller.fechaBase();

    assertThat(resposta.getStatusCode()).as("Sense data la resposta és OK")
        .isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).as("Sense data no hi ha cos")
        .isNull();
  }

  @Test
  void guardarFechaBase_milisegons_desaDataLocal() {
    controller.guardarFechaBase(DATA_MILLIS);

    verify(preferencesService).setFechaBase(DATA);
  }

  @Test
  void descartarLibro_llibreDescartat_actualitzaPreferenciesIBiblioteca() {
    controller.descartarLibro(42, true);

    verify(preferencesService).setDescarte(42, true);
    verify(bibliotecaService).setDescarte(42, true);
  }

  @Test
  void guardarAutoresFavoritos_canvis_desaPreferenciesIDespresActualitzaBiblioteca() {
    Set<String> afegir = Set.of("A");
    Set<String> eliminar = Set.of("B");
    Set<String> resultat = Set.of("A", "C");
    when(preferencesService.getAutoresPreferidos()).thenReturn(resultat);

    ResponseEntity<String> resposta = controller.guardarAutoresFavoritos(afegir, eliminar);

    InOrder ordre = inOrder(preferencesService, bibliotecaService);
    ordre.verify(preferencesService)
        .actualizarAutoresPreferidos(afegir, eliminar);
    ordre.verify(bibliotecaService)
        .actualizaAutoresPreferidos(resultat);
    assertThat(resposta.getBody()).as("Cos de la resposta")
        .isEqualTo("OK");
  }

  @Test
  void guardarIdiomasFavoritos_canvis_desaPreferenciesIActualitzaBiblioteca() {
    Set<String> resultat = Set.of("Catalán");
    when(preferencesService.getIdiomasPreferidos()).thenReturn(resultat);

    controller.guardarIdiomasFavoritos(Set.of("Catalán"), Set.of());

    verify(preferencesService).actualizarIdiomasPreferidos(Set.of("Catalán"), Set.of());
    verify(bibliotecaService).actualizaIdiomasFavoritos(resultat);
  }

  @Test
  void guardarGenerosFavoritos_canvis_desaPreferenciesIActualitzaBiblioteca() {
    Set<String> resultat = Set.of("Humor");
    when(preferencesService.getGenerosPreferidos()).thenReturn(resultat);

    controller.guardarGenerosFavoritos(Set.of("Humor"), Set.of("Drama"));

    verify(preferencesService).actualizarGenerosPreferidos(Set.of("Humor"), Set.of("Drama"));
    verify(bibliotecaService).actualizaGenerosFavoritos(resultat);
  }
}
