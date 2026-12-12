package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

/**
 * Sección de autores: la lista de elementos con la columna de país, su filtro y
 * la edición manual del país.
 */
public class SeccionAutores extends SeccionElementos {

  /** Cabecera de la columna de país. */
  public static final String COLUMNA_PAIS = "País";

  private static final String TEXTO_AYUDA_FILTRO_PAIS = "país...";

  private final Locator raiz;
  private final Page pagina;

  SeccionAutores(Locator raiz, Page pagina) {
    super(raiz);
    this.raiz = raiz;
    this.pagina = pagina;
  }

  /**
   * Devuelve el país mostrado de un autor.
   *
   * @param nombre nombre del autor
   * @return localizador del texto del país
   */
  public Locator paisDe(String nombre) {
    return tabla().fila(nombre)
        .locator("td[data-label='" + COLUMNA_PAIS + "'] .pais-autor");
  }

  /**
   * Devuelve el campo de filtro por país.
   *
   * @return localizador del campo
   */
  public Locator filtroPais() {
    return tabla().filtro(TEXTO_AYUDA_FILTRO_PAIS);
  }

  /**
   * Escribe un texto en el filtro por país.
   *
   * @param texto texto del filtro
   */
  public void filtraPorPais(String texto) {
    filtroPais().fill(texto);
  }

  /**
   * Borra el filtro por país con el icono del campo.
   */
  public void borraFiltroPais() {
    tabla().borraFiltro(filtroPais());
  }

  /**
   * Devuelve el texto con el número de autores cuyo país se conoce.
   *
   * @return localizador del texto
   */
  public Locator resumenPaises() {
    return raiz.locator(".paises-conocidos");
  }

  /**
   * Fija a mano el país de un autor con el botón de su celda y el diálogo.
   *
   * @param nombre nombre del autor
   * @param pais   país a escribir
   */
  public void fijaPais(String nombre,
      String pais) {
    tabla().fila(nombre)
        .locator("td[data-label='" + COLUMNA_PAIS + "'] a.editar-pais")
        .click();
    Locator dialogo = pagina.locator(".modal.is-active");
    dialogo.locator("input")
        .fill(pais);
    dialogo.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Guardar"))
        .click();
  }
}
