package org.greeneyed.epl.librarian.e2e.paginas;

import java.util.regex.Pattern;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Tabla paginada con ordenación, filtros por columna y paginación en el
 * servidor.
 * <p>
 * Concentra los selectores que dependen del componente de tabla del frontend:
 * si cambia el componente, solo hay que adaptar esta clase.
 */
public class Tabla {

  private final Locator raiz;

  /**
   * Crea la tabla a partir del contenedor que incluye la tabla y su paginación.
   *
   * @param raiz contenedor de la tabla
   */
  public Tabla(Locator raiz) {
    this.raiz = raiz;
  }

  /**
   * Devuelve las filas de datos visibles, sin las filas de detalle.
   *
   * @return localizador de las filas
   */
  public Locator filas() {
    return raiz.locator("table > tbody > tr:has(td[data-label])");
  }

  /**
   * Devuelve la fila que tiene una celda con exactamente el texto indicado.
   *
   * @param texto contenido de la celda
   * @return localizador de la fila
   */
  public Locator fila(String texto) {
    return filas().filter(new Locator.FilterOptions().setHas(raiz.page()
        .getByRole(AriaRole.CELL, new Page.GetByRoleOptions().setName(texto)
            .setExact(true))));
  }

  /**
   * Devuelve los botones de filtro de una columna en la fila que tiene una celda
   * con exactamente el texto indicado.
   *
   * @param textoFila contenido de una celda de la fila
   * @param columna   etiqueta de la cabecera
   * @return localizador de los botones
   */
  public Locator botonesFiltro(String textoFila,
      String columna) {
    return fila(textoFila).locator("td[data-label='" + columna + "'] a.boton-filtro");
  }

  /**
   * Devuelve el botón de filtro de una fila por su nombre accesible.
   *
   * @param textoFila contenido de una celda de la fila
   * @param nombre    nombre accesible del botón, como "Filtrar por el autor X"
   * @return localizador del botón
   */
  public Locator botonFiltro(String textoFila,
      String nombre) {
    return fila(textoFila).getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(nombre)
        .setExact(true));
  }

  /**
   * Devuelve las celdas de una columna en las filas visibles.
   *
   * @param columna etiqueta de la cabecera
   * @return localizador de las celdas
   */
  public Locator celdasColumna(String columna) {
    return raiz.locator("table > tbody > tr > td[data-label='" + columna + "']");
  }

  /**
   * Devuelve la cabecera de una columna.
   *
   * @param columna etiqueta de la cabecera
   * @return localizador de la cabecera
   */
  public Locator cabecera(String columna) {
    return raiz.locator("table > thead > tr")
        .first()
        .locator("th")
        .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + escapaRegex(columna))));
  }

  /**
   * Escapa los caracteres especiales de una expresión regular. No se usa
   * {@link Pattern#quote(String)} porque Playwright evalúa el patrón como
   * expresión regular de JavaScript, que no admite {@code \Q...\E}.
   */
  private static String escapaRegex(String texto) {
    return texto.replaceAll("[\\\\^$.|?*+()\\[\\]{}#-]", "\\\\$0");
  }

  /**
   * Ordena por una columna haciendo clic en el texto de su cabecera. Un segundo
   * clic invierte el orden.
   *
   * @param columna etiqueta de la cabecera
   */
  public void ordenaPor(String columna) {
    cabecera(columna).locator(".th-wrap")
        .click(new Locator.ClickOptions().setPosition(4, 4));
  }

  /**
   * Devuelve el campo de filtro de una columna identificado por su texto de
   * ayuda.
   *
   * @param textoAyuda texto de ayuda (placeholder) del campo
   * @return localizador del campo
   */
  public Locator filtro(String textoAyuda) {
    return raiz.getByPlaceholder(textoAyuda);
  }

  /**
   * Borra un campo de filtro con el icono de su derecha.
   *
   * @param campo campo de filtro de la tabla
   */
  public void borraFiltro(Locator campo) {
    campo.locator("xpath=..")
        .locator(".icon.is-right")
        .click();
  }

  /**
   * Devuelve la fila de filtros de la cabecera de la tabla.
   *
   * @return localizador de la fila
   */
  public Locator cabecerasFiltro() {
    return raiz.locator("table > thead > tr")
        .nth(1);
  }

  /**
   * Devuelve los campos de filtro de la tabla, en el orden de las columnas.
   *
   * @return localizador de los campos
   */
  public Locator filtros() {
    return raiz.locator("table > thead input[type='text']");
  }

  /**
   * Devuelve el primer campo de filtro de la tabla, para tablas con un solo
   * filtro sin texto de ayuda.
   *
   * @return localizador del campo
   */
  public Locator primerFiltro() {
    return filtros().first();
  }

  /**
   * Devuelve el enlace de una página concreta en la primera barra de paginación.
   *
   * @param numero número de página
   * @return localizador del enlace
   */
  public Locator enlacePagina(int numero) {
    return raiz.locator("nav.pagination")
        .first()
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(Integer.toString(numero))
            .setExact(true));
  }

  /**
   * Devuelve los enlaces de página de la primera barra de paginación.
   *
   * @return localizador de los enlaces
   */
  public Locator enlacesPagina() {
    return raiz.locator("nav.pagination")
        .first()
        .locator("ul.pagination-list a");
  }

  /**
   * Devuelve el enlace de la página actual en la primera barra de paginación.
   *
   * @return localizador del enlace
   */
  public Locator paginaActual() {
    return raiz.locator("nav.pagination")
        .first()
        .locator("a[aria-current='true']");
  }

  /**
   * Pasa a la página siguiente con la primera barra de paginación.
   */
  public void paginaSiguiente() {
    raiz.locator("nav.pagination")
        .first()
        .getByLabel("Next page")
        .click();
  }
}
