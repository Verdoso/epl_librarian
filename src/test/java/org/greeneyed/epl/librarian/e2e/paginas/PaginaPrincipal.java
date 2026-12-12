package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Pantalla principal de la aplicación: cabecera, menú lateral, sumario y
 * sección activa.
 */
public class PaginaPrincipal {

  private final Page pagina;

  private PaginaPrincipal(Page pagina) {
    this.pagina = pagina;
  }

  /**
   * Abre la pantalla principal y espera a que la interfaz esté visible.
   *
   * @param pagina  página del navegador
   * @param urlBase URL base del servidor
   * @return objeto de página de la pantalla principal
   */
  public static PaginaPrincipal abre(Page pagina,
      String urlBase) {
    pagina.navigate(urlBase + "/librarian/");
    pagina.locator("#app")
        .waitFor();
    return new PaginaPrincipal(pagina);
  }

  /**
   * Vuelve a cargar la página y espera a que la interfaz esté visible.
   */
  public void recarga() {
    pagina.reload();
    pagina.locator("#app")
        .waitFor();
  }

  /**
   * Devuelve el indicador de carga que se muestra mientras arranca la interfaz.
   *
   * @return localizador del indicador
   */
  public Locator indicadorCarga() {
    return pagina.locator("#loader");
  }

  /**
   * Devuelve el nombre de la aplicación en la cabecera.
   *
   * @return localizador del nombre
   */
  public Locator nombreAplicacion() {
    return pagina.locator("header .navbar-brand a span")
        .first();
  }

  /**
   * Devuelve el texto de la versión en la cabecera.
   *
   * @return localizador de la versión
   */
  public Locator version() {
    return pagina.locator("header .navbar-brand a span")
        .nth(1);
  }

  /**
   * Devuelve el aviso de nueva versión publicada.
   *
   * @return localizador del enlace del aviso
   */
  public Locator avisoNuevaVersion() {
    return pagina.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Nueva versión"));
  }

  /**
   * Hace clic en el botón de cerrar la aplicación.
   */
  public void cierra() {
    pagina.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("cerrar"))
        .click();
  }

  /**
   * Devuelve la opción del menú lateral de una sección.
   *
   * @param seccion sección
   * @return localizador del elemento de menú
   */
  public Locator opcionMenu(Seccion seccion) {
    return pagina.locator("#user-side-menu li")
        .filter(new Locator.FilterOptions().setHas(pagina.locator("a[title='" + seccion.getEtiqueta() + "']")));
  }

  /**
   * Devuelve las opciones del menú lateral marcadas como activas.
   *
   * @return localizador de las opciones activas
   */
  public Locator opcionesMenuActivas() {
    return pagina.locator("#user-side-menu li.active");
  }

  /**
   * Abre una sección desde el menú lateral.
   *
   * @param seccion sección a abrir
   */
  public void irA(Seccion seccion) {
    pagina.locator("#user-side-menu a[title='" + seccion.getEtiqueta() + "']")
        .click();
  }

  /**
   * Devuelve las notificaciones emergentes visibles.
   *
   * @return localizador de las notificaciones
   */
  public Locator notificaciones() {
    return pagina.locator(".notices .notification");
  }

  /**
   * Despliega el menú lateral, que empieza plegado, para que el sumario y sus
   * acciones sean visibles.
   */
  public void despliegaMenuLateral() {
    pagina.locator("#sidebarToggle")
        .click();
    pagina.locator(".sidebar:not(.toggled)")
        .waitFor();
  }

  /**
   * Devuelve el panel de sumario del menú lateral. Solo es visible con el menú
   * desplegado.
   *
   * @return objeto de página del sumario
   */
  public PanelSumario sumario() {
    return new PanelSumario(pagina.locator("section.summary"));
  }

  /**
   * Devuelve la sección de biblioteca. Debe ser la sección activa.
   *
   * @return objeto de página de la biblioteca
   */
  public SeccionBiblioteca biblioteca() {
    return new SeccionBiblioteca(pagina.locator("#page-wrapper"));
  }

  /**
   * Devuelve la sección de libros de Calibre. Debe ser la sección activa.
   *
   * @return objeto de página de los libros de Calibre
   */
  public SeccionLibrosCalibre librosCalibre() {
    return new SeccionLibrosCalibre(pagina.locator("#page-wrapper"));
  }

  /**
   * Devuelve una sección de lista de elementos (autores, géneros o idiomas). Debe
   * ser la sección activa.
   *
   * @return objeto de página de la lista
   */
  public SeccionElementos elementos() {
    return new SeccionElementos(pagina.locator("#page-wrapper"));
  }

  /**
   * Devuelve la sección de autores, con la columna de país.
   *
   * @return sección de autores
   */
  public SeccionAutores autores() {
    return new SeccionAutores(pagina.locator("#page-wrapper"), pagina);
  }

  /**
   * Devuelve la sección de gráficos. Debe ser la sección activa.
   *
   * @return objeto de página de los gráficos
   */
  public SeccionGraficos graficos() {
    return new SeccionGraficos(pagina.locator("#page-wrapper"));
  }
}
