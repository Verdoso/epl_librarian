package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Sección de libros de la biblioteca de Calibre: tabla con título, autor,
 * idioma y si el libro está en la biblioteca, con un interruptor para mostrar
 * solo los que no están.
 */
public class SeccionLibrosCalibre {

  /** Cabecera de la columna de título. */
  public static final String COLUMNA_TITULO = "Titulo";

  /** Cabecera de la columna de autor. */
  public static final String COLUMNA_AUTOR = "Autor";

  /** Cabecera de la columna de idioma. */
  public static final String COLUMNA_IDIOMA = "Idioma";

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
   * Devuelve la casilla del interruptor de favoritos de la cabecera de una
   * columna.
   *
   * @param columna etiqueta de la cabecera ({@link #COLUMNA_AUTOR} o
   *                {@link #COLUMNA_IDIOMA})
   * @return localizador de la casilla
   */
  public Locator interruptorFavoritos(String columna) {
    return tabla.cabecera(columna)
        .locator("input[type='checkbox']");
  }

  /**
   * Cambia el interruptor de favoritos de la cabecera de una columna.
   *
   * @param columna etiqueta de la cabecera ({@link #COLUMNA_AUTOR} o
   *                {@link #COLUMNA_IDIOMA})
   */
  public void conmutaFavoritos(String columna) {
    tabla.cabecera(columna)
        .locator("label.switch")
        .click();
  }

  /**
   * Marca o desmarca la casilla de mostrar solo los libros puntuados.
   */
  public void conmutaSoloPuntuados() {
    tabla.cabecerasFiltro()
        .getByText("Solo puntuados")
        .click();
  }

  /**
   * Devuelve la casilla de mostrar solo los libros puntuados.
   *
   * @return localizador de la casilla
   */
  public Locator casillaSoloPuntuados() {
    return tabla.cabecerasFiltro()
        .getByRole(AriaRole.CHECKBOX, new Locator.GetByRoleOptions().setName("Solo puntuados"));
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
   * Devuelve el campo de filtro de la columna de idioma, el cuarto de la tabla.
   *
   * @return localizador del campo
   */
  public Locator filtroIdioma() {
    return tabla.filtros()
        .nth(3);
  }

  /**
   * Devuelve el campo de filtro de la columna de autor, el tercero de la tabla.
   *
   * @return localizador del campo
   */
  public Locator filtroAutor() {
    return tabla.filtros()
        .nth(2);
  }

  /**
   * Devuelve el campo de filtro de la columna de colección, el segundo de la
   * tabla.
   *
   * @return localizador del campo
   */
  public Locator filtroColeccion() {
    return tabla.filtros()
        .nth(1);
  }

  /**
   * Borra un campo de filtro con el icono de su derecha.
   *
   * @param campo campo de filtro de la tabla, p. ej. {@link #filtroIdioma()}
   */
  public void borraFiltro(Locator campo) {
    tabla.borraFiltro(campo);
  }

  /**
   * Filtra la tabla por el idioma de un libro con el botón de su celda.
   *
   * @param titulo título del libro
   */
  public void filtraPorIdiomaDe(String titulo) {
    tabla.botonesFiltro(titulo, "Idioma")
        .click();
  }

  /**
   * Devuelve el campo de filtro de la columna de géneros, el quinto de la tabla.
   *
   * @return localizador del campo
   */
  public Locator filtroGenero() {
    return tabla.filtros()
        .nth(4);
  }

  /**
   * Devuelve los botones de filtro de los géneros de un libro.
   *
   * @param titulo título del libro
   * @return localizador de los botones
   */
  public Locator botonesFiltroGenero(String titulo) {
    return tabla.botonesFiltro(titulo, "Géneros");
  }

  /**
   * Filtra la tabla por uno de los géneros de un libro con su botón.
   *
   * @param titulo título del libro
   * @param genero nombre del género
   */
  public void filtraPorGenero(String titulo,
      String genero) {
    tabla.botonFiltro(titulo, "Filtrar por el género " + genero)
        .click();
  }

  /**
   * Puntúa un libro haciendo clic en una de sus estrellas.
   *
   * @param titulo    título del libro
   * @param estrellas número de estrellas, de 1 a 5
   */
  public void puntua(String titulo,
      int estrellas) {
    tabla.fila(titulo)
        .locator(".rate-item")
        .nth(estrellas - 1)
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
   * Escribe las notas propias en el detalle desplegado y las guarda.
   *
   * @param notas texto de las notas
   */
  public void guardaNotas(String notas) {
    detalle().locator("textarea")
        .fill(notas);
    detalle().getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Guardar notas"))
        .click();
  }
}
