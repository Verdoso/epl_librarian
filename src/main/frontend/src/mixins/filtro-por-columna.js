// Filtrado de una tabla por el valor de una columna desde los botones de filtro de sus celdas.
// El componente ha de tener la tabla en la referencia "table", el dato "page" y el método loadAsyncData.
// También aplica las peticiones de filtro de otras secciones (mutación "pideFiltro") dirigidas al
// componente, que se identifica por su nombre.

// Interruptor de "solo favoritos" de cada columna filtrable
const INTERRUPTOR_FAVORITOS_POR_CAMPO = {
  POR_AUTOR: "soloAutoresFavoritos",
  POR_IDIOMA: "soloIdiomasFavoritos",
  POR_GENERO: "soloGenerosFavoritos"
};

export default {
  props: ["peticionfiltro"],
  watch: {
    peticionfiltro: function() {
      this.aplicaPeticionFiltro();
    }
  },
  mounted() {
    // La sección se puede crear al abrirla con una petición de filtro
    this.aplicaPeticionFiltro();
  },
  methods: {
    // Vacía la caja de búsqueda de la columna; la tabla avisa del cambio de filtros
    limpiaFiltro(props) {
      props.filters[props.column.field] = "";
    },
    aplicaPeticionFiltro() {
      const peticion = this.peticionfiltro;
      if (!peticion || peticion.seccion !== this.$options.name || peticion.momento === this.momentoUltimaPeticion) {
        return;
      }
      this.momentoUltimaPeticion = peticion.momento;
      this.$nextTick(() => this.filtraPor(peticion.campo, peticion.valor));
    },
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
