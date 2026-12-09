package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Sección de biblioteca: tabla de libros con filtros, interruptores de
 * favoritos y novedades, fecha base y detalle de cada libro.
 */
public class SeccionBiblioteca {

  private final Locator raiz;
  private final Tabla tabla;

  SeccionBiblioteca(Locator raiz) {
    this.raiz = raiz;
    this.tabla = new Tabla(raiz);
  }

  /**
   * Devuelve la tabla de libros.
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
    return tabla.celdasColumna(ColumnaLibros.TITULO.getEtiqueta());
  }

  /**
   * Devuelve las celdas de una columna en las filas visibles.
   *
   * @param columna columna
   * @return localizador de las celdas
   */
  public Locator celdas(ColumnaLibros columna) {
    return tabla.celdasColumna(columna.getEtiqueta());
  }

  /**
   * Devuelve la cabecera de una columna.
   *
   * @param columna columna
   * @return localizador de la cabecera
   */
  public Locator cabecera(ColumnaLibros columna) {
    return tabla.cabecera(columna.getEtiqueta());
  }

  /**
   * Devuelve el campo de filtro de una columna.
   *
   * @param columna columna filtrable
   * @return localizador del campo
   */
  public Locator filtro(ColumnaLibros columna) {
    return tabla.filtro(columna.getTextoAyudaFiltro());
  }

  /**
   * Escribe un texto en el filtro de una columna.
   *
   * @param columna columna filtrable
   * @param texto   texto del filtro
   */
  public void filtra(ColumnaLibros columna,
      String texto) {
    filtro(columna).fill(texto);
  }

  /**
   * Borra el filtro de una columna con el icono del campo.
   *
   * @param columna columna filtrable
   */
  public void borraFiltro(ColumnaLibros columna) {
    filtro(columna).locator("xpath=..")
        .locator(".icon.is-right")
        .click();
  }

  /**
   * Ordena por una columna; un segundo clic invierte el orden.
   *
   * @param columna columna ordenable
   */
  public void ordenaPor(ColumnaLibros columna) {
    tabla.ordenaPor(columna.getEtiqueta());
  }

  /**
   * Devuelve la casilla del interruptor de la cabecera de una columna (favoritos,
   * novedades, propiedad o descartados).
   *
   * @param columna columna con interruptor
   * @return localizador de la casilla
   */
  public Locator interruptor(ColumnaLibros columna) {
    return cabecera(columna).locator("input[type='checkbox']");
  }

  /**
   * Cambia el estado del interruptor de la cabecera de una columna.
   *
   * @param columna columna con interruptor
   */
  public void conmuta(ColumnaLibros columna) {
    cabecera(columna).locator("label.switch")
        .click();
  }

  /**
   * Devuelve el selector de libros por página.
   *
   * @return localizador del selector
   */
  public Locator selectorPorPagina() {
    return raiz.locator("#numero_por_pagina select");
  }

  /**
   * Cambia el número de libros por página.
   *
   * @param porPagina valor del selector
   */
  public void muestraPorPagina(int porPagina) {
    selectorPorPagina().selectOption(Integer.toString(porPagina));
  }

  /**
   * Devuelve el campo de la fecha base de novedades.
   *
   * @return localizador del campo
   */
  public Locator fechaBase() {
    return raiz.locator("#fecha_base input");
  }

  /**
   * Fija la fecha base de novedades en el día de hoy con el botón del calendario.
   */
  public void fijaFechaBaseHoy() {
    fechaBase().click();
    raiz.locator("#fecha_base")
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("hoy"))
        .click();
  }

  /**
   * Despliega el detalle de un libro.
   *
   * @param titulo título del libro
   */
  public void abreDetalle(String titulo) {
    tabla.fila(titulo)
        .locator("td.chevron-cell a")
        .click();
  }

  /**
   * Devuelve el detalle desplegado.
   *
   * @return localizador del detalle
   */
  public Locator detalle() {
    return raiz.locator("table > tbody > tr.detail");
  }

  /**
   * Hace clic en el botón de descartar o volver a mostrar un libro.
   *
   * @param titulo título del libro
   */
  public void conmutaDescarte(String titulo) {
    tabla.fila(titulo)
        .locator("td[data-label='" + ColumnaLibros.DESCARTE.getEtiqueta() + "'] button")
        .click();
  }

  /**
   * Devuelve las miniaturas de portada de la tabla.
   *
   * @return localizador de las imágenes
   */
  public Locator miniaturas() {
    return tabla.filas()
        .locator("figure img");
  }

  /**
   * Devuelve el botón para filtrar por la colección de un libro.
   *
   * @param titulo título del libro
   * @return localizador del botón; no existe si el libro no tiene colección
   */
  public Locator botonFiltroColeccion(String titulo) {
    return tabla.botonesFiltro(titulo, "Coleccion");
  }

  /**
   * Filtra la tabla por la colección de un libro con el botón de su celda.
   *
   * @param titulo título del libro
   */
  public void filtraPorColeccionDe(String titulo) {
    botonFiltroColeccion(titulo).click();
  }

  /**
   * Devuelve los botones para filtrar por cada autor de un libro.
   *
   * @param titulo título del libro
   * @return localizador de los botones
   */
  public Locator botonesFiltroAutor(String titulo) {
    return tabla.botonesFiltro(titulo, "Autor");
  }

  /**
   * Filtra la tabla por uno de los autores de un libro con su botón.
   *
   * @param titulo título del libro
   * @param autor  nombre del autor
   */
  public void filtraPorAutor(String titulo,
      String autor) {
    tabla.botonFiltro(titulo, "Filtrar por el autor " + autor)
        .click();
  }

  /**
   * Filtra la tabla por el idioma de un libro con el botón de su celda.
   *
   * @param titulo título del libro
   */
  public void filtraPorIdiomaDe(String titulo) {
    tabla.botonesFiltro(titulo, "Idiomas")
        .click();
  }
}
