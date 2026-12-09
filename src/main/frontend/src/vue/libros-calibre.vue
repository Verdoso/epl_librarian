<template>
  <section>
    <div class="numero-por-pagina">
      <b-field label="Por página" horizontal>
        <b-select v-model="perPage" @update:model-value="cambioPorPagina">
          <option value="10">10</option>
          <option value="15">15</option>
          <option value="25">25</option>
          <option value="50">50</option>
          <option value="100">100</option>
        </b-select>
      </b-field>
    </div>
    <b-table
      ref="table"
      :data="data"
      :loading="loading"
      :total="total"
      :per-page="perPage"
      v-model:current-page="page"
      :default-sort-direction="defaultSortOrder"
      :default-sort="[sortField, sortOrder]"
      :page-input="true"
      paginated
      backend-pagination
      backend-sorting
      backend-filtering
      pagination-position="both"
      aria-next-label="Next page"
      aria-previous-label="Previous page"
      aria-page-label="Page"
      aria-current-label="Current page"
      @filters-change="onFilterChange"
      @page-change="onPageChange"
      @sort="onSort"
      striped
    >
      <b-table-column field="POR_TITULO" label="Titulo" searchable sortable width="30%" v-slot="props">
        {{ props.row.titulo }}
      </b-table-column>

      <b-table-column field="POR_COLECCION" label="Coleccion" searchable sortable width="20%" v-slot="props">
        <boton-filtro :valor="props.row.coleccion" descripcion="la colección" @filtrar="filtraPor('POR_COLECCION', $event)"></boton-filtro>
        {{ props.row.coleccionCompleta }}
      </b-table-column>

      <b-table-column field="POR_AUTOR" label="Autor" searchable sortable width="25%">
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <!-- .stop: el clic en los interruptores de las cabeceras no debe ordenar la columna -->
          <b-tooltip class="onlyFilter" @click.stop :label="soloAutoresFavoritos ? 'Click para todos los autores' : 'Click para solo autores favoritos'" position="is-left" dashed>
            <b-switch v-model="soloAutoresFavoritos" @update:model-value="cambioFavoritos()" />
          </b-tooltip>
        </template>
        <template v-slot="props">
          <lista-autores :autor="props.row.autor" @filtrar="filtraPor('POR_AUTOR', $event)"></lista-autores>
        </template>
      </b-table-column>

      <b-table-column field="POR_IDIOMA" label="Idioma" searchable sortable width="15%">
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <b-tooltip class="onlyFilter" @click.stop :label="soloIdiomasFavoritos ? 'Click para todos los idiomas' : 'Click para solo idiomas favoritos'" position="is-left" dashed>
            <b-switch v-model="soloIdiomasFavoritos" @update:model-value="cambioFavoritos()" />
          </b-tooltip>
        </template>
        <template v-slot="props">
          <boton-filtro :valor="props.row.idioma" descripcion="el idioma" @filtrar="filtraPor('POR_IDIOMA', $event)"></boton-filtro>
          {{ props.row.idioma }}
        </template>
      </b-table-column>

      <b-table-column field="POR_BIBLIOTECA" label="Biblioteca" sortable centered width="10%">
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <!-- .stop: el clic en el interruptor de la cabecera no debe ordenar la columna -->
          <b-tooltip class="onlyFilter" @click.stop :label="soloNoEnBiblioteca ? 'Click para mostrar también los que están en la biblioteca' : 'Click para mostrar solo los que no están en la biblioteca'" position="is-left" dashed>
            <b-switch v-model="soloNoEnBiblioteca" @update:model-value="cambioSoloNoEnBiblioteca()" />
          </b-tooltip>
        </template>
        <template v-slot="props">
          <b-icon
            pack="fa"
            :type="props.row.enBiblioteca ? 'is-success' : 'is-danger'"
            :icon="props.row.enBiblioteca ? 'check' : 'times'"
          ></b-icon>
        </template>
      </b-table-column>
    </b-table>
  </section>
</template>

<script>
import axios from "axios";
import Bottleneck from "bottleneck";
import { EventBus } from "../event-bus";
import filtroPorColumna from "../mixins/filtro-por-columna";

const limiter = new Bottleneck({
  maxConcurrent: 1,
  highWater: 1,
  strategy: Bottleneck.strategy.LEAK
});

export default {
  mixins: [filtroPorColumna],
  props: ["lastupdate"],
  data() {
    return {
      data: [],
      total: 0,
      loading: false,
      sortField: "POR_TITULO",
      sortOrder: "asc",
      defaultSortOrder: "asc",
      page: 1,
      filters: null,
      perPage: 15,
      soloNoEnBiblioteca: false,
      soloAutoresFavoritos: false,
      soloIdiomasFavoritos: false
    };
  },
  methods: {
    /*
     * Carga asíncrona de la página de libros de Calibre
     */
    loadAsyncData() {
      const params = new URLSearchParams({
        orden: this.sortField,
        numero_pagina: this.page,
        desc: this.sortOrder == "desc" ? "true" : "false",
        filtro_titulo: this.filterOnCriteria("POR_TITULO"),
        filtro_coleccion: this.filterOnCriteria("POR_COLECCION"),
        filtro_autor: this.filterOnCriteria("POR_AUTOR"),
        filtro_idioma: this.filterOnCriteria("POR_IDIOMA"),
        por_pagina: this.perPage,
        solo_no_en_biblioteca: this.soloNoEnBiblioteca,
        favoritos_autores: this.soloAutoresFavoritos,
        favoritos_idiomas: this.soloIdiomasFavoritos
      });

      this.loading = true;
      limiter.schedule(() => axios.get(`/librarian/calibre/libros?${params}`))
        .then(({ data }) => {
          this.data = data.results;
          this.total = data.total;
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
    filterOnCriteria(criteria) {
      if (this.filters == null || this.filters[criteria] == null) {
        return "";
      }
      return this.filters[criteria];
    },
    onPageChange(page) {
      this.page = page;
      this.loadAsyncData();
    },
    onFilterChange(filters) {
      this.filters = filters;
      this.page = 1;
      this.loadAsyncData();
    },
    onSort(field, order) {
      this.sortField = field;
      this.sortOrder = order;
      this.loadAsyncData();
    },
    cambioPorPagina() {
      this.page = 1;
      this.loadAsyncData();
    },
    cambioSoloNoEnBiblioteca() {
      this.page = 1;
      this.loadAsyncData();
    },
    cambioFavoritos() {
      this.page = 1;
      this.loadAsyncData();
    }
  },
  watch: {
    // Han cambiado los favoritos: solo afecta a la tabla si se están filtrando
    lastupdate: function() {
      if (this.soloAutoresFavoritos || this.soloIdiomasFavoritos) {
        this.loadAsyncData();
      }
    }
  },
  mounted() {
    this.loadAsyncData();
    EventBus.$on("updatedCalibre", () => {
      this.loadAsyncData();
    });
    EventBus.$on("updatedData", (payload) => {
      if (payload === "Correct") {
        this.loadAsyncData();
      }
    });
  }
};
</script>
