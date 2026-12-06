package org.greeneyed.epl.librarian.e2e.pagines;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Panell de sumari del menú lateral: totals de la biblioteca i accions de
 * sincronització.
 */
public class PanellSumari {

  private final Locator arrel;

  PanellSumari(Locator arrel) {
    this.arrel = arrel;
  }

  /**
   * Retorna el títol del sumari, que inclou la data d'actualització.
   *
   * @return localitzador del títol
   */
  public Locator titol() {
    return arrel.locator("caption");
  }

  /**
   * Retorna el valor d'una fila del sumari.
   *
   * @param concepte etiqueta de la fila (Libros, Autores, Idiomas o Generos)
   * @return localitzador del valor
   */
  public Locator valor(String concepte) {
    return arrel.locator("tr:has(th:text-is('" + concepte + "')) td");
  }

  /**
   * Retorna el botó de sincronització amb Calibre.
   *
   * @return localitzador del botó
   */
  public Locator botoCalibre() {
    return arrel.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Integración con Calibre"));
  }

  /**
   * Retorna el botó de recàrrega de la biblioteca des d'ePubLibre.
   *
   * @return localitzador del botó
   */
  public Locator botoRecarregar() {
    return arrel.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Recargar biblioteca"));
  }
}
