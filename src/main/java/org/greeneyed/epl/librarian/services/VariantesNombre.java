package org.greeneyed.epl.librarian.services;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Formas de escribir el nombre de un autor del catálogo con las que buscarlo en
 * Wikidata, de la más fiable a la menos: el nombre tal cual, el nombre
 * normalizado y, para los nombres con dos apellidos unidos por «y», el nombre
 * sin el segundo.
 */
final class VariantesNombre {

  /**
   * Forma de escribir un nombre.
   *
   * @param texto   nombre que se busca
   * @param parcial si le falta parte del nombre original, por lo que solo vale si
   *                encuentra a un escritor
   */
  record Variante(String texto, boolean parcial) {
  }

  private static final String CONJUNCION = "y";
  private static final int PALABRAS_MINIMAS_ANTES_DE_CONJUNCION = 2;
  private static final Pattern ESPACIOS = Pattern.compile("\\s+");
  private static final Pattern APOSTROFOS = Pattern.compile("[‘’´`]");
  private static final Pattern MARIA_ABREVIADO = Pattern.compile("(?<![\\p{L}])M\\.?\\s?ª\\.?(?=\\s)");
  private static final Pattern ORDEN_RELIGIOSA = Pattern.compile(",?\\s+(S\\.\\s?J|O\\.\\s?P|O\\.\\s?S\\.\\s?B|O\\.\\s?F\\.\\s?M)\\.?$");
  private static final Pattern INICIALES_JUNTAS = Pattern.compile("(?<=\\b\\p{Lu}\\.)(?=\\p{Lu}\\.?)");

  private VariantesNombre() {
  }

  /**
   * Devuelve las formas de escribir un nombre, sin repetidas, de la más fiable a
   * la menos.
   *
   * @param nombre nombre del autor en el catálogo
   * @return variantes; la primera es siempre el nombre tal cual
   */
  static List<Variante> de(String nombre) {
    List<Variante> variantes = new ArrayList<>();
    variantes.add(new Variante(nombre, false));
    String normalizado = normaliza(nombre);
    anade(variantes, new Variante(normalizado, false));
    String sinSegundoApellido = sinSegundoApellido(normalizado);
    if (sinSegundoApellido != null) {
      anade(variantes, new Variante(sinSegundoApellido, true));
    }
    return variantes;
  }

  private static void anade(List<Variante> variantes,
      Variante variante) {
    if (!variante.texto()
        .isEmpty() && variantes.stream()
            .noneMatch(existente -> existente.texto()
                .equals(variante.texto()))) {
      variantes.add(variante);
    }
  }

  /**
   * Normaliza un nombre como suele aparecer en Wikidata: espacios simples,
   * apóstrofo recto, María sin abreviar, iniciales separadas por espacios y sin
   * las siglas de una orden religiosa al final.
   *
   * @param nombre nombre del autor
   * @return nombre normalizado
   */
  static String normaliza(String nombre) {
    String normalizado = ESPACIOS.matcher(nombre.strip())
        .replaceAll(" ");
    normalizado = APOSTROFOS.matcher(normalizado)
        .replaceAll("'");
    normalizado = MARIA_ABREVIADO.matcher(normalizado)
        .replaceAll("María");
    normalizado = ORDEN_RELIGIOSA.matcher(normalizado)
        .replaceAll("");
    normalizado = INICIALES_JUNTAS.matcher(normalizado)
        .replaceAll(" ");
    return ESPACIOS.matcher(normalizado)
        .replaceAll(" ")
        .strip();
  }

  /**
   * Quita el segundo apellido de un nombre con los apellidos unidos por «y»:
   * «Braulio Foz y Burges» pasa a «Braulio Foz». Sin la «y» no se sabe si la
   * última palabra es un apellido («Ana Requena Aguilar») o si el nombre de pila
   * es compuesto («Kevin James Kage»), así que no se quita nada.
   *
   * @param nombre nombre normalizado
   * @return nombre sin el segundo apellido, o nulo si no tiene esa forma
   */
  static String sinSegundoApellido(String nombre) {
    List<String> palabras = Arrays.asList(nombre.split(" "));
    int conjuncion = palabras.indexOf(CONJUNCION);
    if (conjuncion >= PALABRAS_MINIMAS_ANTES_DE_CONJUNCION && conjuncion == palabras.size() - 2) {
      return String.join(" ", palabras.subList(0, conjuncion));
    }
    return null;
  }
}
