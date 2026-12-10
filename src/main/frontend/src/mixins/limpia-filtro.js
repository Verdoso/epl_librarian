// Vaciado de las cajas de búsqueda de las columnas de una tabla de Buefy, con el icono de su derecha.

export default {
  methods: {
    // Vacía la caja de búsqueda de la columna; la tabla avisa del cambio de filtros
    limpiaFiltro(props) {
      props.filters[props.column.field] = "";
    }
  }
};
