package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;

/**
 * Sección de libros de la biblioteca de Calibre: tabla con título, autor,
 * idioma y si el libro está en la biblioteca, con un interruptor para mostrar
 * solo los que no están.
 */
public class SeccionLibrosCalibre {

  /** Cabecera de la columna de título. */
  public static final String COLUMNA_TITULO = "Titulo";

  /** Cabecera de la columna de presencia en la biblioteca. */
  public static final String COLUMNA_BIBLIOTECA = "Biblioteca";

  private final Locator raiz;
  private final Tabla tabla;

  SeccionLibrosCalibre(Locator raiz) {
    this.raiz = raiz;
    this.tabla = new Tabla(raiz);
  }

  /**
   * Devuelve el selector de libros por página.
   *
   * @return localizador del selector
   */
  public Locator selectorPorPagina() {
    return raiz.locator(".numero-por-pagina select");
  }

  /**
   * Devuelve la barra de paginación superior de la tabla.
   *
   * @return localizador de la barra
   */
  public Locator paginacionSuperior() {
    return raiz.locator("nav.pagination")
        .first();
  }

  /**
   * Devuelve la tabla de libros de Calibre.
   *
   * @return tabla
   */
  public Tabla tabla() {
    return tabla;
  }

  /**
   * Devuelve los títulos de las filas visibles.
   *
   * @return localizador de las celdas de título
   */
  public Locator titulos() {
    return tabla.celdasColumna(COLUMNA_TITULO);
  }

  /**
   * Devuelve el icono que indica si un libro está en la biblioteca.
   *
   * @param titulo título del libro
   * @return localizador del icono
   */
  public Locator iconoBiblioteca(String titulo) {
    return tabla.fila(titulo)
        .locator("td[data-label='" + COLUMNA_BIBLIOTECA + "'] i");
  }

  /**
   * Cambia el interruptor de mostrar solo los libros que no están en la
   * biblioteca.
   */
  public void conmutaSoloNoEnBiblioteca() {
    tabla.cabecera(COLUMNA_BIBLIOTECA)
        .locator("label.switch")
        .click();
  }
}
