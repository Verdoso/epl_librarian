package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;

/**
 * Sección de lista de elementos (autores, géneros o idiomas): tabla con el
 * número de libros de cada elemento, casillas para marcarlos como favoritos e
 * interruptor para mostrar solo los favoritos.
 */
public class SeccionElementos {

  /** Cabecera de la columna de nombre. */
  public static final String COLUMNA_NOMBRE = "Nombre";

  /** Cabecera de la columna de número de libros. */
  public static final String COLUMNA_LIBROS = "# libros";

  /** Cabecera de la columna de número de libros en Calibre. */
  public static final String COLUMNA_LIBROS_CALIBRE = "# en Calibre";

  private final Locator raiz;
  private final Tabla tabla;

  SeccionElementos(Locator raiz) {
    this.raiz = raiz;
    this.tabla = new Tabla(raiz);
  }

  /**
   * Devuelve la tabla de elementos.
   *
   * @return tabla
   */
  public Tabla tabla() {
    return tabla;
  }

  /**
   * Devuelve los nombres de las filas visibles.
   *
   * @return localizador de las celdas de nombre
   */
  public Locator nombres() {
    return tabla.celdasColumna(COLUMNA_NOMBRE);
  }

  /**
   * Devuelve el número de libros de un elemento.
   *
   * @param nombre nombre del elemento
   * @return localizador de la celda
   */
  public Locator librosDe(String nombre) {
    return tabla.fila(nombre)
        .locator("td[data-label='" + COLUMNA_LIBROS + "']");
  }

  /**
   * Devuelve el número de libros en Calibre de un elemento.
   *
   * @param nombre nombre del elemento
   * @return localizador de la celda
   */
  public Locator librosEnCalibreDe(String nombre) {
    return tabla.fila(nombre)
        .locator("td[data-label='" + COLUMNA_LIBROS_CALIBRE + "']");
  }

  /**
   * Devuelve la casilla de favorito de un elemento.
   *
   * @param nombre nombre del elemento
   * @return localizador de la casilla
   */
  public Locator casillaFavorito(String nombre) {
    return tabla.fila(nombre)
        .locator("input[type='checkbox']");
  }

  /**
   * Marca o desmarca un elemento como favorito.
   *
   * @param nombre nombre del elemento
   */
  public void conmutaFavorito(String nombre) {
    tabla.fila(nombre)
        .locator("td.checkbox-cell label")
        .click();
  }

  /**
   * Escribe un texto en el filtro por nombre.
   *
   * @param texto texto del filtro
   */
  public void filtra(String texto) {
    tabla.primerFiltro()
        .fill(texto);
  }

  /**
   * Hace doble clic en un elemento para ver sus libros en la biblioteca.
   *
   * @param nombre nombre del elemento
   */
  public void abreLibrosConDobleClic(String nombre) {
    tabla.fila(nombre)
        .dblclick();
  }

  /**
   * Pulsa el botón de filtro de la columna de libros de un elemento para ver sus
   * libros en la biblioteca.
   *
   * @param nombre nombre del elemento
   */
  public void abreLibrosEnBiblioteca(String nombre) {
    botonFiltro(nombre, COLUMNA_LIBROS).click();
  }

  /**
   * Pulsa el botón de filtro de la columna de libros en Calibre de un elemento
   * para ver sus libros en Calibre.
   *
   * @param nombre nombre del elemento
   */
  public void abreLibrosEnCalibre(String nombre) {
    botonFiltro(nombre, COLUMNA_LIBROS_CALIBRE).click();
  }

  /**
   * Devuelve el botón de filtro de una columna de un elemento.
   *
   * @param nombre  nombre del elemento
   * @param columna cabecera de la columna
   * @return localizador del botón
   */
  public Locator botonFiltro(String nombre,
      String columna) {
    return tabla.fila(nombre)
        .locator("td[data-label='" + columna + "'] a.boton-filtro");
  }

  /**
   * Devuelve el interruptor de mostrar solo los favoritos.
   *
   * @param etiqueta texto del interruptor
   * @return localizador de la casilla
   */
  public Locator interruptorFavoritos(String etiqueta) {
    return raiz.locator("label.switch")
        .filter(new Locator.FilterOptions().setHasText(etiqueta))
        .locator("input[type='checkbox']");
  }

  /**
   * Cambia el estado del interruptor de mostrar solo los favoritos.
   *
   * @param etiqueta texto del interruptor
   */
  public void conmutaFavoritos(String etiqueta) {
    raiz.locator("label.switch")
        .filter(new Locator.FilterOptions().setHasText(etiqueta))
        .click();
  }
}
