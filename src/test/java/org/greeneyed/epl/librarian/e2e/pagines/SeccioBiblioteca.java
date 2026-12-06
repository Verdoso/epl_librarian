package org.greeneyed.epl.librarian.e2e.pagines;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Secció de biblioteca: taula de llibres amb filtres, interruptors de favorits
 * i novetats, data base i detall de cada llibre.
 */
public class SeccioBiblioteca {

  private final Locator arrel;
  private final Taula taula;

  SeccioBiblioteca(Locator arrel) {
    this.arrel = arrel;
    this.taula = new Taula(arrel);
  }

  /**
   * Retorna la taula de llibres.
   *
   * @return taula
   */
  public Taula taula() {
    return taula;
  }

  /**
   * Retorna els títols de les files visibles.
   *
   * @return localitzador de les cel·les de títol
   */
  public Locator titols() {
    return taula.cellesColumna(ColumnaLlibres.TITOL.getEtiqueta());
  }

  /**
   * Retorna les cel·les d'una columna a les files visibles.
   *
   * @param columna columna
   * @return localitzador de les cel·les
   */
  public Locator celles(ColumnaLlibres columna) {
    return taula.cellesColumna(columna.getEtiqueta());
  }

  /**
   * Retorna la capçalera d'una columna.
   *
   * @param columna columna
   * @return localitzador de la capçalera
   */
  public Locator capcalera(ColumnaLlibres columna) {
    return taula.capcalera(columna.getEtiqueta());
  }

  /**
   * Retorna el camp de filtre d'una columna.
   *
   * @param columna columna filtrable
   * @return localitzador del camp
   */
  public Locator filtre(ColumnaLlibres columna) {
    return taula.filtre(columna.getTextAjudaFiltre());
  }

  /**
   * Escriu un text al filtre d'una columna.
   *
   * @param columna columna filtrable
   * @param text    text del filtre
   */
  public void filtra(ColumnaLlibres columna,
      String text) {
    filtre(columna).fill(text);
  }

  /**
   * Esborra el filtre d'una columna amb la icona del camp.
   *
   * @param columna columna filtrable
   */
  public void esborraFiltre(ColumnaLlibres columna) {
    filtre(columna).locator("xpath=..")
        .locator(".icon.is-right")
        .click();
  }

  /**
   * Ordena per una columna; un segon clic inverteix l'ordre.
   *
   * @param columna columna ordenable
   */
  public void ordenaPer(ColumnaLlibres columna) {
    taula.ordenaPer(columna.getEtiqueta());
  }

  /**
   * Retorna la casella de l'interruptor de la capçalera d'una columna (favorits,
   * novetats, propietat o descartats).
   *
   * @param columna columna amb interruptor
   * @return localitzador de la casella
   */
  public Locator interruptor(ColumnaLlibres columna) {
    return capcalera(columna).locator("input[type='checkbox']");
  }

  /**
   * Canvia l'estat de l'interruptor de la capçalera d'una columna.
   *
   * @param columna columna amb interruptor
   */
  public void commuta(ColumnaLlibres columna) {
    capcalera(columna).locator("label.switch")
        .click();
  }

  /**
   * Retorna el selector de llibres per pàgina.
   *
   * @return localitzador del selector
   */
  public Locator selectorPerPagina() {
    return arrel.locator("#numero_por_pagina select");
  }

  /**
   * Canvia el nombre de llibres per pàgina.
   *
   * @param perPagina valor del selector
   */
  public void mostraPerPagina(int perPagina) {
    selectorPerPagina().selectOption(Integer.toString(perPagina));
  }

  /**
   * Retorna el camp de la data base de novetats.
   *
   * @return localitzador del camp
   */
  public Locator dataBase() {
    return arrel.locator("#fecha_base input");
  }

  /**
   * Fixa la data base de novetats al dia d'avui amb el botó del calendari.
   */
  public void fixaDataBaseAvui() {
    dataBase().click();
    arrel.locator("#fecha_base")
        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("hoy"))
        .click();
  }

  /**
   * Desplega el detall d'un llibre.
   *
   * @param titol títol del llibre
   */
  public void obreDetall(String titol) {
    taula.fila(titol)
        .locator("td.chevron-cell a")
        .click();
  }

  /**
   * Retorna el detall desplegat.
   *
   * @return localitzador del detall
   */
  public Locator detall() {
    return arrel.locator("table > tbody > tr.detail");
  }

  /**
   * Fa clic al botó de descartar o tornar a mostrar un llibre.
   *
   * @param titol títol del llibre
   */
  public void commutaDescart(String titol) {
    taula.fila(titol)
        .locator("td[data-label='" + ColumnaLlibres.DESCART.getEtiqueta() + "'] button")
        .click();
  }

  /**
   * Retorna les miniatures de portada de la taula.
   *
   * @return localitzador de les imatges
   */
  public Locator miniatures() {
    return taula.files()
        .locator("figure img");
  }
}
