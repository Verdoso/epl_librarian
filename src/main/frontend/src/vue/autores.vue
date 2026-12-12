<template>
  <section>
    <div>
      <b-field>
        <p class="control">
          <b-switch
            v-model="soloAutoresFavoritos"
            @update:model-value="cambioAutoresFavoritos()"
          >Solo autores favoritos</b-switch>
        </p>
      </b-field>
      <p v-if="totalAutores > 0" class="help paises-conocidos">
        País conocido de {{ Intl.NumberFormat('ca').format(autoresConPais) }} de {{ Intl.NumberFormat('ca').format(totalAutores) }} autores
      </p>
    </div>
    <b-table
      ref="table"
      :data="data"
      :loading="loading"
      :total="total"
      :per-page="perPage"
      :default-sort-direction="defaultSortOrder"
      :default-sort="[sortField, sortOrder]"
      v-model:checked-rows="checkedRows"
      :is-row-checkable="(row) => true"
      checkable
      checkbox-position="left"
      paginated
      backend-pagination
      backend-sorting
      backend-filtering
      pagination-position="top"
      aria-next-label="Next page"
      aria-previous-label="Previous page"
      aria-page-label="Page"
      aria-current-label="Current page"
      @filters-change="onFilterChange"
      @page-change="onPageChange"
      @sort="onSort"
    >
      <b-table-column field="POR_AUTOR" label="Nombre" sortable searchable>
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="autor..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot="props">{{ props.row.nombre }}</template>
      </b-table-column>

      <b-table-column field="POR_PAIS" label="País" sortable searchable>
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="país..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot="props">
          <span class="pais-autor">{{ props.row.pais }}</span>
          <a
            class="editar-pais"
            role="button"
            title="Fijar el país a mano"
            aria-label="Fijar el país a mano"
            @click.stop="editaPais(props.row)"
          ><b-icon pack="fa" icon="pencil" size="is-small"></b-icon></a>
        </template>
      </b-table-column>

      <b-table-column field="POR_LIBROS" label="# libros" sortable v-slot="props">
        <boton-filtro
          v-if="props.row.libros > 0"
          :valor="props.row.nombre"
          descripcion="el autor"
          titulo="Ver sus libros en la biblioteca"
          @filtrar="abreLibrosEn('biblioteca', $event)"
        ></boton-filtro>
        {{ props.row.libros }}
      </b-table-column>

      <b-table-column
        v-if="$store.state.calibreIntegration"
        field="POR_LIBROS_CALIBRE"
        label="# en Calibre"
        sortable
        v-slot="props"
      >
        <boton-filtro
          v-if="props.row.librosCalibre > 0"
          :valor="props.row.nombre"
          descripcion="el autor"
          titulo="Ver sus libros en Calibre"
          @filtrar="abreLibrosEn('libros-calibre', $event)"
        ></boton-filtro>
        {{ props.row.librosCalibre }}
      </b-table-column>
    </b-table>
  </section>
</template>

<script>
import axios from "axios";
import Bottleneck from "bottleneck";
import limpiaFiltro from "../mixins/limpia-filtro";


const limiter = new Bottleneck({
  maxConcurrent: 1,
  highWater: 1,
  strategy: Bottleneck.strategy.LEAK

});

// Escapa un texto para mostrarlo dentro del HTML de un diálogo
function escapaHtml(texto) {
  const elemento = document.createElement("span");
  elemento.textContent = texto;
  return elemento.innerHTML;
}

export default {
  mixins: [limpiaFiltro],
  data() {
    return {
      data: [],
      checkedRows: [],
      total: 0,
      loading: false,
      sortField: "POR_AUTOR",
      sortOrder: "asc",
      defaultSortOrder: "asc",
      page: 1,
      filters: null,
      perPage: 15,
      soloAutoresFavoritos: false,
      autoresConPais: 0,
      totalAutores: 0
    };
  },
  methods: {
    loadAsyncData() {
      const params = [
        `orden=${this.sortField}`,
        `numero_pagina=${this.page}`,
        `desc=${this.sortOrder == "desc" ? "true" : "false"}`,
        `filtro_autor=${encodeURIComponent(this.filterOnCriteria("POR_AUTOR"))}`,
        `filtro_pais=${encodeURIComponent(this.filterOnCriteria("POR_PAIS"))}`,
        `por_pagina=${this.perPage}`,
        `favoritos_autores=${this.soloAutoresFavoritos}`
      ].join("&");

      this.loading = true;
      limiter.schedule(() => axios.get(`/librarian/autores?${params}`))
        .then(({ data }) => {
          this.data = [];
          this.checkedRows = [];
          this.total = data.total;
          data.results.forEach(item => {
            this.data.push(item);
            if (item.favorito) {
              this.checkedRows.push(item);
            }
          });
          this.$nextTick(() => {
            this.loading = false;
          });
        })
        .catch(error => {
          this.$nextTick(() => {
            this.data = [];
            this.total = 0;
            this.loading = false;
            console.error(error);
          });
        });
    },
    /*
     * Handle page-change event
     */
    filterOnCriteria(criteria) {
      if (this.filters == null) {
        return "";
      } else if (this.filters[criteria] == null) {
        return "";
      } else {
        return this.filters[criteria];
      }
    },
    /*
     * Handle page-change event
     */
    onPageChange(page) {
      this.page = page;
      this.loadAsyncData();
    },
    /*
     * Handle filter-change event
     */
    onFilterChange(filters) {
      this.filters = filters;
      this.loadAsyncData();
    },
    /*
     * Handle sort event
     */
    onSort(field, order) {
      this.sortField = field;
      this.sortOrder = order;
      this.loadAsyncData();
    },
    // Abre la sección indicada con sus libros filtrados por este elemento
    abreLibrosEn(seccion, nombre) {
      this.$store.commit("pideFiltro", { seccion: seccion, campo: "POR_AUTOR", valor: nombre });
    },
    // Lee del sumario cuántos autores tienen país
    cargaPaisesConocidos() {
      axios.get("/librarian/sumario")
        .then(({ data }) => {
          this.autoresConPais = data.autoresConPais || 0;
          this.totalAutores = data.autores || 0;
        })
        .catch(error => console.error(error));
    },
    // Pide el país de un autor para fijarlo a mano
    editaPais(row) {
      this.$buefy.dialog.prompt({
        title: "País del autor",
        message: `País o países de <b>${escapaHtml(row.nombre)}</b>, separados por comas. Si lo dejas vacío, se usará el país obtenido automáticamente.`,
        inputAttrs: { value: row.pais || "", maxlength: 100, required: false, placeholder: "p. ej. España" },
        confirmText: "Guardar",
        cancelText: "Cancelar",
        trapFocus: true,
        onConfirm: valor => this.guardaPais(row, valor)
      });
    },
    guardaPais(row, pais) {
      axios
        .put("/librarian/autores/pais", { nombre: row.nombre, pais: pais })
        .then(({ data }) => {
          row.pais = data.pais;
          this.cargaPaisesConocidos();
          this.$buefy.notification.open({ type: "is-info", duration: 2000, message: "País guardado.", hasIcon: true });
        })
        .catch(error => {
          const detalle = error.response && error.response.data && error.response.data.message ? error.response.data.message : error;
          this.$buefy.notification.open({ type: "is-danger", duration: 5000, message: "Error guardando el país: " + detalle, hasIcon: true });
          console.error(error);
        });
    },
    containsObject(obj, list) {
      return list.some(elem => elem === obj);
    },
    cambioAutoresFavoritos() {
      this.loadAsyncData();
    },
    guardarFavoritos() {
      var formData = new FormData();
      formData.append(
        "autoresFavoritos",
        this.checkedRows.map(row => row.nombre).join(",")
      );
      formData.append(
        "autoresNoFavoritos",
        this.data
          .filter(row => !this.containsObject(row, this.checkedRows))
          .map(row => row.nombre)
          .join(",")
      );
      axios
        .post("/librarian/preferences/autoresFavoritos", formData, {
          headers: { "Content-Type": "multipart/form-data;charset=UTF-8" }
        })
        .then(response => {
          this.$store.commit("markUpdate");
        })
        .catch(error => {
          this.$buefy.notification.open({
            type: "is-danger",
            duration: 5000,
            message: "Error almacenando autores favoritos: " + error,
            hasIcon: true
          });
          throw error;
        });
    }
  },
  watch: {
    checkedRows: function() {
      if(!this.loading) {
        this.guardarFavoritos();
      }
    }
  },
  mounted() {
    this.loadAsyncData();
    this.cargaPaisesConocidos();
  }
};
</script>

<style scoped>
.editar-pais {
  margin-left: 0.4em;
  opacity: 0.5;
}
.editar-pais:hover {
  opacity: 1;
}
.paises-conocidos {
  margin-bottom: 0.5em;
}
</style>
