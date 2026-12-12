package org.greeneyed.epl.librarian.services.model;

import static com.googlecode.cqengine.query.QueryFactory.all;
import static com.googlecode.cqengine.query.QueryFactory.and;
import static com.googlecode.cqengine.query.QueryFactory.contains;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.services.BibliotecaService.ElementOrdering;

import com.googlecode.cqengine.attribute.Attribute;
import com.googlecode.cqengine.query.Query;
import com.googlecode.cqengine.query.option.QueryOptions;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;

@Data
@Slf4j
public class BusquedaElemento<O> {
  private final int numeroPagina;
  private final int porPagina;
  private final ElementOrdering<O> ordering;
  private final boolean reversed;
  private final boolean soloFavoritos;
  private final String filtro;
  private final Attribute<O, String> atributoFiltroAdicional;
  private final String filtroAdicional;

  /**
   * Crea una búsqueda que solo filtra por el atributo de ordenación.
   *
   * @param numeroPagina  número de página, empezando por 1
   * @param porPagina     elementos por página
   * @param ordering      criterio de ordenación
   * @param reversed      si la ordenación es descendente
   * @param soloFavoritos si solo se devuelven los favoritos
   * @param filtro        texto que ha de contener el atributo de ordenación
   */
  public BusquedaElemento(int numeroPagina, int porPagina, ElementOrdering<O> ordering, boolean reversed, boolean soloFavoritos, String filtro) {
    this(numeroPagina, porPagina, ordering, reversed, soloFavoritos, filtro, null, null);
  }

  /**
   * Crea una búsqueda que filtra por el atributo de ordenación y por otro
   * atributo.
   *
   * @param numeroPagina            número de página, empezando por 1
   * @param porPagina               elementos por página
   * @param ordering                criterio de ordenación
   * @param reversed                si la ordenación es descendente
   * @param soloFavoritos           si solo se devuelven los favoritos
   * @param filtro                  texto que ha de contener el atributo de
   *                                ordenación
   * @param atributoFiltroAdicional atributo del filtro adicional, ya normalizado
   * @param filtroAdicional         texto que ha de contener el atributo del
   *                                filtro adicional
   */
  public BusquedaElemento(int numeroPagina, int porPagina, ElementOrdering<O> ordering, boolean reversed, boolean soloFavoritos, String filtro,
      Attribute<O, String> atributoFiltroAdicional, String filtroAdicional) {
    this.numeroPagina = numeroPagina;
    this.porPagina = porPagina;
    this.ordering = ordering;
    this.reversed = reversed;
    this.soloFavoritos = soloFavoritos;
    this.filtro = filtro;
    this.atributoFiltroAdicional = atributoFiltroAdicional;
    this.filtroAdicional = filtroAdicional;
  }

  public QueryOptions getQueryOptions() {
    return reversed ? ordering.getQueryOptionsDescending() : ordering.getQueryOptionsAscending();
  }

  public Query<O> getQuery() {
    Query<O> query;
    List<Query<O>> partialQueries = Arrays
        .asList(getPartialQuery(getFiltro(), ordering.getSortAttribute()),
            atributoFiltroAdicional == null ? null : getPartialQuery(filtroAdicional, atributoFiltroAdicional))
        .stream()
        .filter(Objects::nonNull)
        .collect(Collectors.toList());
    if (partialQueries.isEmpty()) {
      query = all(ordering.getSortAttribute()
          .getObjectType());
    } else {
      query = partialQueries.get(0);
      for (int i = 1; i < partialQueries.size(); i++) {
        query = and(query, partialQueries.get(i));
      }
    }
    log.trace("Query: {}", query);
    return query;
  }

  private Query<O> getPartialQuery(final String criterio,
      final Attribute<O, String> campo) {
    if (StringUtils.isNotBlank(criterio)) {
      return contains(campo, Libro.flattenToAscii(criterio));
    } else
      return null;
  }
}