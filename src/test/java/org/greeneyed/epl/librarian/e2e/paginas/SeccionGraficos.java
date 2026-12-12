package org.greeneyed.epl.librarian.e2e.paginas;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.AriaRole;

/**
 * Sección de gráficos: una pestaña para los autores, los géneros, los idiomas y
 * los países con más libros.
 */
public class SeccionGraficos {

  private static final String DETECTA_DIBUJO = "canvas => { const c = canvas.getContext('2d'); "
      + "if (canvas.width === 0 || canvas.height === 0) { return false; } " + "const d = c.getImageData(0, 0, canvas.width, canvas.height).data; "
      + "for (let i = 3; i < d.length; i += 4) { if (d[i] !== 0) { return true; } } return false; }";

  private final Locator raiz;

  SeccionGraficos(Locator raiz) {
    this.raiz = raiz;
  }

  /**
   * Devuelve la pestaña de un gráfico.
   *
   * @param nombre texto de la pestaña (Autores, Generos, Idiomas o Países)
   * @return localizador de la pestaña
   */
  public Locator pestana(String nombre) {
    return raiz.getByRole(AriaRole.TAB)
        .filter(new Locator.FilterOptions().setHasText(nombre));
  }

  /**
   * Abre la pestaña de un gráfico.
   *
   * @param nombre texto de la pestaña
   */
  public void abrePestana(String nombre) {
    pestana(nombre).click();
  }

  /**
   * Devuelve el lienzo de un gráfico.
   *
   * @param idGrafico identificador del gráfico (autores-chart, generos-chart,
   *                  idiomas-chart o paises-chart)
   * @return localizador del lienzo
   */
  public Locator grafico(String idGrafico) {
    return raiz.locator("canvas#" + idGrafico);
  }

  /**
   * Indica si el lienzo de un gráfico tiene algún píxel dibujado.
   *
   * @param idGrafico identificador del gráfico
   * @return cierto si el gráfico no está vacío
   */
  public boolean estaDibujado(String idGrafico) {
    return (Boolean) grafico(idGrafico).evaluate(DETECTA_DIBUJO);
  }

  /**
   * Devuelve el interruptor para mostrar los datos de la biblioteca de Calibre en
   * la pestaña activa.
   *
   * @return localizador del interruptor
   */
  public Locator interruptorCalibre() {
    return raiz.locator("[role='tabpanel']:visible label.switch")
        .filter(new Locator.FilterOptions().setHasText("Mi biblioteca calibre"));
  }
}
