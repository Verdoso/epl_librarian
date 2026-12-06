package org.greeneyed.epl.librarian.e2e;

import java.util.Set;

import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.EplCSVProcessor.UpdateSpec;
import org.greeneyed.epl.librarian.services.PreferencesService;

import lombok.RequiredArgsConstructor;

/**
 * Deixa l'aplicació en un estat conegut abans de cada test e2e: preferències
 * sense favorits ni descartats, tots els filtres per defecte desmarcats, la
 * data base de {@link DadesProvaE2E#DATA_BASE} i la biblioteca de prova
 * carregada.
 */
@RequiredArgsConstructor
public class EstatAplicacioE2E {

  private final PreferencesService preferencesService;

  private final BibliotecaService bibliotecaService;

  /**
   * Restableix les preferències i torna a carregar la biblioteca de prova.
   */
  public void restableix() {
    restableixFavorits();
    restableixMarcats();
    preferencesService.getDescartadosOcultos()
        .forEach(id -> preferencesService.setDescarte(id, false));
    preferencesService.setFechaBase(DadesProvaE2E.DATA_BASE);
    bibliotecaService.update(new UpdateSpec(DadesProvaE2E.DATA_ACTUALITZACIO, DadesProvaE2E.llibres(), true));
  }

  /**
   * Marca autors com a favorits, com si s'haguessin triat a la interfície.
   *
   * @param autors noms dels autors
   */
  public void marcaAutorsFavorits(String... autors) {
    preferencesService.actualizarAutoresPreferidos(Set.of(autors), Set.of());
    bibliotecaService.actualizaAutoresPreferidos(preferencesService.getAutoresPreferidos());
  }

  /**
   * Marca idiomes com a favorits, com si s'haguessin triat a la interfície.
   *
   * @param idiomes noms dels idiomes
   */
  public void marcaIdiomesFavorits(String... idiomes) {
    preferencesService.actualizarIdiomasPreferidos(Set.of(idiomes), Set.of());
    bibliotecaService.actualizaIdiomasFavoritos(preferencesService.getIdiomasPreferidos());
  }

  /**
   * Marca gèneres com a favorits, com si s'haguessin triat a la interfície.
   *
   * @param generes noms dels gèneres
   */
  public void marcaGeneresFavorits(String... generes) {
    preferencesService.actualizarGenerosPreferidos(Set.of(generes), Set.of());
    bibliotecaService.actualizaGenerosFavoritos(preferencesService.getGenerosPreferidos());
  }

  /**
   * Descarta un llibre, com si s'hagués fet a la interfície.
   *
   * @param idLlibre identificador del llibre
   */
  public void descarta(int idLlibre) {
    preferencesService.setDescarte(idLlibre, true);
    bibliotecaService.setDescarte(idLlibre, true);
  }

  private void restableixFavorits() {
    preferencesService.actualizarAutoresPreferidos(Set.of(), preferencesService.getAutoresPreferidos());
    preferencesService.actualizarIdiomasPreferidos(Set.of(), preferencesService.getIdiomasPreferidos());
    preferencesService.actualizarGenerosPreferidos(Set.of(), preferencesService.getGenerosPreferidos());
  }

  private void restableixMarcats() {
    preferencesService.actualizarAutoresPreferidosMarcado(Boolean.FALSE);
    preferencesService.actualizarIdiomasPreferidosMarcado(Boolean.FALSE);
    preferencesService.actualizarGenerosPreferidosMarcado(Boolean.FALSE);
    preferencesService.actualizarDescartadosOcultosMarcado(Boolean.FALSE);
    preferencesService.actualizarSoloNoEnPropiedadMarcado(Boolean.FALSE);
  }
}
