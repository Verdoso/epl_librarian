package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Panel de sumario del menú lateral: totales de la biblioteca y acciones de
 * sincronización.
 */
public class PanelSumario {

  private final Locator raiz;

  PanelSumario(Locator raiz) {
    this.raiz = raiz;
  }

  /**
   * Devuelve el título del sumario, que incluye la fecha de actualización.
   *
   * @return localizador del título
   */
  public Locator titulo() {
    return raiz.locator("caption");
  }

  /**
   * Devuelve el valor de una fila del sumario.
   *
   * @param concepto etiqueta de la fila (Libros, Autores, Idiomas o Generos)
   * @return localizador del valor
   */
  public Locator valor(String concepto) {
    return raiz.locator("tr:has(th:text-is('" + concepto + "')) td");
  }

  /**
   * Devuelve el botón de sincronización con Calibre.
   *
   * @return localizador del botón
   */
  public Locator botonCalibre() {
    return raiz.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Integración con Calibre"));
  }

  /**
   * Devuelve el botón de recarga de la biblioteca desde ePubLibre.
   *
   * @return localizador del botón
   */
  public Locator botonRecargar() {
    return raiz.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Recargar biblioteca"));
  }
}
