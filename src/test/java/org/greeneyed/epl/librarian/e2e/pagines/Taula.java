package org.greeneyed.epl.librarian.e2e.pagines;

import java.util.regex.Pattern;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Taula paginada amb ordenació, filtres per columna i paginació al servidor.
 * <p>
 * Concentra els selectors que depenen del component de taula del frontend: si
 * canvia el component, només cal adaptar aquesta classe.
 */
public class Taula {

  private final Locator arrel;

  /**
   * Crea la taula a partir del contenidor que inclou la taula i la seva
   * paginació.
   *
   * @param arrel contenidor de la taula
   */
  public Taula(Locator arrel) {
    this.arrel = arrel;
  }

  /**
   * Retorna les files de dades visibles, sense les files de detall.
   *
   * @return localitzador de les files
   */
  public Locator files() {
    return arrel.locator("table > tbody > tr:has(td[data-label])");
  }

  /**
   * Retorna la fila que té una cel·la amb exactament el text indicat.
   *
   * @param text contingut de la cel·la
   * @return localitzador de la fila
   */
  public Locator fila(String text) {
    return files().filter(new Locator.FilterOptions().setHas(arrel.page()
        .getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName(text)
            .setExact(true))));
  }

  /**
   * Retorna les cel·les d'una columna a les files visibles.
   *
   * @param columna etiqueta de la capçalera
   * @return localitzador de les cel·les
   */
  public Locator cellesColumna(String columna) {
    return arrel.locator("table > tbody > tr > td[data-label='" + columna + "']");
  }

  /**
   * Retorna la capçalera d'una columna.
   *
   * @param columna etiqueta de la capçalera
   * @return localitzador de la capçalera
   */
  public Locator capcalera(String columna) {
    return arrel.locator("table > thead > tr")
        .first()
        .locator("th")
        .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + escapaRegex(columna))));
  }

  /**
   * Escapa els caràcters especials d'una expressió regular. No s'usa
   * {@link Pattern#quote(String)} perquè Playwright avalua el patró com a
   * expressió regular de JavaScript, que no admet {@code \Q...\E}.
   */
  private static String escapaRegex(String text) {
    return text.replaceAll("[\\\\^$.|?*+()\\[\\]{}#-]", "\\\\$0");
  }

  /**
   * Ordena per una columna fent clic al text de la seva capçalera. Un segon clic
   * inverteix l'ordre.
   *
   * @param columna etiqueta de la capçalera
   */
  public void ordenaPer(String columna) {
    capcalera(columna).locator(".th-wrap")
        .click(new Locator.ClickOptions().setPosition(4, 4));
  }

  /**
   * Retorna el camp de filtre d'una columna identificat pel seu text d'ajuda.
   *
   * @param textAjuda text d'ajuda (placeholder) del camp
   * @return localitzador del camp
   */
  public Locator filtre(String textAjuda) {
    return arrel.getByPlaceholder(textAjuda);
  }

  /**
   * Retorna el primer camp de filtre de la taula, per a taules amb un sol filtre
   * sense text d'ajuda.
   *
   * @return localitzador del camp
   */
  public Locator primerFiltre() {
    return arrel.locator("table > thead input[type='text']")
        .first();
  }

  /**
   * Retorna l'enllaç d'una pàgina concreta a la primera barra de paginació.
   *
   * @param numero número de pàgina
   * @return localitzador de l'enllaç
   */
  public Locator enllacPagina(int numero) {
    return arrel.locator("nav.pagination")
        .first()
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(Integer.toString(numero))
            .setExact(true));
  }

  /**
   * Retorna els enllaços de pàgina de la primera barra de paginació.
   *
   * @return localitzador dels enllaços
   */
  public Locator enllacosPagina() {
    return arrel.locator("nav.pagination")
        .first()
        .locator("ul.pagination-list a");
  }

  /**
   * Retorna l'enllaç de la pàgina actual a la primera barra de paginació.
   *
   * @return localitzador de l'enllaç
   */
  public Locator paginaActual() {
    return arrel.locator("nav.pagination")
        .first()
        .locator("a[aria-current='true']");
  }

  /**
   * Passa a la pàgina següent amb la primera barra de paginació.
   */
  public void seguentPagina() {
    arrel.locator("nav.pagination")
        .first()
        .getByLabel("Next page")
        .click();
  }
}
