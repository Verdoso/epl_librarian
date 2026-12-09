// Filtrado de una tabla por el valor de una columna desde los botones de filtro de sus celdas.
// El componente ha de tener la tabla en la referencia "table", el dato "page" y el método loadAsyncData.

// Interruptor de "solo favoritos" de cada columna filtrable
const INTERRUPTOR_FAVORITOS_POR_CAMPO = {
  POR_AUTOR: "soloAutoresFavoritos",
  POR_IDIOMA: "soloIdiomasFavoritos",
  POR_GENERO: "soloGenerosFavoritos"
};

export default {
  methods: {
    filtraPor(campo, valor) {
      // Con el filtro, la página actual puede quedar fuera de rango
      this.page = 1;
      // Si solo se muestran los favoritos de la columna, el valor elegido podría quedar oculto
      const favoritos = INTERRUPTOR_FAVORITOS_POR_CAMPO[campo];
      if (favoritos && favoritos in this.$data) {
        this[favoritos] = false;
      }
      if (this.$refs.table.filters[campo] === valor) {
        // El filtro no cambia, así que la tabla no avisará: hay que recargar a mano
        this.loadAsyncData();
      } else {
        this.$refs.table.filters[campo] = valor;
      }
    }
  }
};
