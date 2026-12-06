package org.greeneyed.epl.librarian.e2e.pagines;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Secció de gràfics: una pestanya per als autors, els gèneres i els idiomes amb
 * més llibres.
 */
public class SeccioGrafics {

  private static final String DETECTA_DIBUIX = "canvas => { const c = canvas.getContext('2d'); "
      + "if (canvas.width === 0 || canvas.height === 0) { return false; } " + "const d = c.getImageData(0, 0, canvas.width, canvas.height).data; "
      + "for (let i = 3; i < d.length; i += 4) { if (d[i] !== 0) { return true; } } return false; }";

  private final Locator arrel;

  SeccioGrafics(Locator arrel) {
    this.arrel = arrel;
  }

  /**
   * Retorna la pestanya d'un gràfic.
   *
   * @param nom text de la pestanya (Autores, Generos o Idiomas)
   * @return localitzador de la pestanya
   */
  public Locator pestanya(String nom) {
    return arrel.getByRole(AriaRole.TAB)
        .filter(new Locator.FilterOptions().setHasText(nom));
  }

  /**
   * Obre la pestanya d'un gràfic.
   *
   * @param nom text de la pestanya
   */
  public void obrePestanya(String nom) {
    pestanya(nom).locator("a")
        .click();
  }

  /**
   * Retorna el llenç d'un gràfic.
   *
   * @param idGrafic identificador del gràfic (autores-chart, generos-chart o
   *                 idiomas-chart)
   * @return localitzador del llenç
   */
  public Locator grafic(String idGrafic) {
    return arrel.locator("canvas#" + idGrafic);
  }

  /**
   * Indica si el llenç d'un gràfic té algun píxel dibuixat.
   *
   * @param idGrafic identificador del gràfic
   * @return cert si el gràfic no és buit
   */
  public boolean estaDibuixat(String idGrafic) {
    return (Boolean) grafic(idGrafic).evaluate(DETECTA_DIBUIX);
  }

  /**
   * Retorna l'interruptor per mostrar les dades de la biblioteca de Calibre a la
   * pestanya activa.
   *
   * @return localitzador de l'interruptor
   */
  public Locator interruptorCalibre() {
    return arrel.locator("[role='tabpanel']:visible label.switch")
        .filter(new Locator.FilterOptions().setHasText("Mi biblioteca calibre"));
  }
}
