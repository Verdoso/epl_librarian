package org.greeneyed.epl.librarian.e2e.pagines;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Pantalla principal de l'aplicació: capçalera, menú lateral, sumari i secció
 * activa.
 */
public class PaginaPrincipal {

  private final Page pagina;

  private PaginaPrincipal(Page pagina) {
    this.pagina = pagina;
  }

  /**
   * Obre la pantalla principal i espera que la interfície estigui visible.
   *
   * @param pagina  pàgina del navegador
   * @param urlBase URL base del servidor
   * @return objecte de pàgina de la pantalla principal
   */
  public static PaginaPrincipal obre(Page pagina,
      String urlBase) {
    pagina.navigate(urlBase + "/librarian/");
    pagina.locator("#app")
        .waitFor();
    return new PaginaPrincipal(pagina);
  }

  /**
   * Torna a carregar la pàgina i espera que la interfície estigui visible.
   */
  public void recarrega() {
    pagina.reload();
    pagina.locator("#app")
        .waitFor();
  }

  /**
   * Retorna l'indicador de càrrega que es mostra mentre arrenca la interfície.
   *
   * @return localitzador de l'indicador
   */
  public Locator indicadorCarrega() {
    return pagina.locator("#loader");
  }

  /**
   * Retorna el nom de l'aplicació a la capçalera.
   *
   * @return localitzador del nom
   */
  public Locator nomAplicacio() {
    return pagina.locator("header .navbar-brand a span")
        .first();
  }

  /**
   * Retorna el text de la versió a la capçalera.
   *
   * @return localitzador de la versió
   */
  public Locator versio() {
    return pagina.locator("header .navbar-brand a span")
        .nth(1);
  }

  /**
   * Retorna l'avís de nova versió publicada.
   *
   * @return localitzador de l'enllaç de l'avís
   */
  public Locator avisNovaVersio() {
    return pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Nueva versión"));
  }

  /**
   * Fa clic al botó de tancar l'aplicació.
   */
  public void tanca() {
    pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("cerrar"))
        .click();
  }

  /**
   * Retorna l'opció del menú lateral d'una secció.
   *
   * @param seccio secció
   * @return localitzador de l'element de menú
   */
  public Locator opcioMenu(Seccio seccio) {
    return pagina.locator("#user-side-menu li")
        .filter(new Locator.FilterOptions().setHas(pagina.locator("a[title='" + seccio.getEtiqueta() + "']")));
  }

  /**
   * Retorna les opcions del menú lateral marcades com a actives.
   *
   * @return localitzador de les opcions actives
   */
  public Locator opcionsMenuActives() {
    return pagina.locator("#user-side-menu li.active");
  }

  /**
   * Obre una secció des del menú lateral.
   *
   * @param seccio secció a obrir
   */
  public void vesA(Seccio seccio) {
    pagina.locator("#user-side-menu a[title='" + seccio.getEtiqueta() + "']")
        .click();
  }

  /**
   * Retorna les notificacions emergents visibles.
   *
   * @return localitzador de les notificacions
   */
  public Locator notificacions() {
    return pagina.locator(".notices .notification");
  }

  /**
   * Desplega el menú lateral, que comença plegat, perquè el sumari i les seves
   * accions siguin visibles.
   */
  public void desplegaMenuLateral() {
    pagina.locator("#sidebarToggle")
        .click();
    pagina.locator(".sidebar:not(.toggled)")
        .waitFor();
  }

  /**
   * Retorna el panell de sumari del menú lateral. Només és visible amb el menú
   * desplegat.
   *
   * @return objecte de pàgina del sumari
   */
  public PanellSumari sumari() {
    return new PanellSumari(pagina.locator("section.summary"));
  }

  /**
   * Retorna la secció de biblioteca. Cal que sigui la secció activa.
   *
   * @return objecte de pàgina de la biblioteca
   */
  public SeccioBiblioteca biblioteca() {
    return new SeccioBiblioteca(pagina.locator("#page-wrapper"));
  }

  /**
   * Retorna una secció de llista d'elements (autors, gèneres o idiomes). Cal que
   * sigui la secció activa.
   *
   * @return objecte de pàgina de la llista
   */
  public SeccioElements elements() {
    return new SeccioElements(pagina.locator("#page-wrapper"));
  }

  /**
   * Retorna la secció de gràfics. Cal que sigui la secció activa.
   *
   * @return objecte de pàgina dels gràfics
   */
  public SeccioGrafics grafics() {
    return new SeccioGrafics(pagina.locator("#page-wrapper"));
  }
}
