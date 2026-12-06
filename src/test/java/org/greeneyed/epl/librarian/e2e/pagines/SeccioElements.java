package org.greeneyed.epl.librarian.e2e.pagines;

import com.microsoft.playwright.Locator;

/**
 * Secció de llista d'elements (autors, gèneres o idiomes): taula amb el nombre
 * de llibres de cada element, caselles per marcar-los com a favorits i
 * interruptor per mostrar només els favorits.
 */
public class SeccioElements {

  /** Capçalera de la columna de nom. */
  public static final String COLUMNA_NOM = "Nombre";

  /** Capçalera de la columna de nombre de llibres. */
  public static final String COLUMNA_LLIBRES = "# libros";

  private final Locator arrel;
  private final Taula taula;

  SeccioElements(Locator arrel) {
    this.arrel = arrel;
    this.taula = new Taula(arrel);
  }

  /**
   * Retorna la taula d'elements.
   *
   * @return taula
   */
  public Taula taula() {
    return taula;
  }

  /**
   * Retorna els noms de les files visibles.
   *
   * @return localitzador de les cel·les de nom
   */
  public Locator noms() {
    return taula.cellesColumna(COLUMNA_NOM);
  }

  /**
   * Retorna el nombre de llibres d'un element.
   *
   * @param nom nom de l'element
   * @return localitzador de la cel·la
   */
  public Locator llibresDe(String nom) {
    return taula.fila(nom)
        .locator("td[data-label='" + COLUMNA_LLIBRES + "']");
  }

  /**
   * Retorna la casella de favorit d'un element.
   *
   * @param nom nom de l'element
   * @return localitzador de la casella
   */
  public Locator casellaFavorit(String nom) {
    return taula.fila(nom)
        .locator("input[type='checkbox']");
  }

  /**
   * Marca o desmarca un element com a favorit.
   *
   * @param nom nom de l'element
   */
  public void commutaFavorit(String nom) {
    taula.fila(nom)
        .locator("td.checkbox-cell label")
        .click();
  }

  /**
   * Escriu un text al filtre per nom.
   *
   * @param text text del filtre
   */
  public void filtra(String text) {
    taula.primerFiltre()
        .fill(text);
  }

  /**
   * Fa doble clic a un element per veure'n els llibres a la biblioteca.
   *
   * @param nom nom de l'element
   */
  public void obreLlibresDe(String nom) {
    taula.fila(nom)
        .dblclick();
  }

  /**
   * Retorna l'interruptor de mostrar només els favorits.
   *
   * @param etiqueta text de l'interruptor
   * @return localitzador de la casella
   */
  public Locator interruptorFavorits(String etiqueta) {
    return arrel.locator("label.switch")
        .filter(new Locator.FilterOptions().setHasText(etiqueta))
        .locator("input[type='checkbox']");
  }

  /**
   * Canvia l'estat de l'interruptor de mostrar només els favorits.
   *
   * @param etiqueta text de l'interruptor
   */
  public void commutaFavorits(String etiqueta) {
    arrel.locator("label.switch")
        .filter(new Locator.FilterOptions().setHasText(etiqueta))
        .click();
  }
}
