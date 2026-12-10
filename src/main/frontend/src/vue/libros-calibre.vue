<template>
  <section>
    <div class="numero-por-pagina">
      <b-field label="Por página" horizontal>
        <b-select v-model="perPage" @update:model-value="recargaDesdePrimeraPagina">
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
      detailed
      detail-key="idCalibre"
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
      <b-table-column field="POR_TITULO" label="Titulo" searchable sortable width="25%">
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="titulo..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot="props">
          {{ props.row.titulo }}
        </template>
      </b-table-column>

      <b-table-column field="POR_COLECCION" label="Coleccion" searchable sortable width="20%">
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="colección..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot="props">
          <boton-filtro :valor="props.row.coleccion" descripcion="la colección" @filtrar="filtraPor('POR_COLECCION', $event)"></boton-filtro>
          {{ props.row.coleccionCompleta }}
        </template>
      </b-table-column>

      <b-table-column field="POR_AUTOR" label="Autor" searchable sortable width="25%">
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="autor..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <!-- .stop: el clic en los interruptores de las cabeceras no debe ordenar la columna -->
          <b-tooltip class="onlyFilter" @click.stop :label="soloAutoresFavoritos ? 'Click para todos los autores' : 'Click para solo autores favoritos'" position="is-left" dashed>
            <b-switch v-model="soloAutoresFavoritos" @update:model-value="recargaDesdePrimeraPagina()" />
          </b-tooltip>
        </template>
        <template v-slot="props">
          <lista-autores :autor="props.row.autor" @filtrar="filtraPor('POR_AUTOR', $event)"></lista-autores>
        </template>
      </b-table-column>

      <b-table-column field="POR_IDIOMA" label="Idioma" searchable sortable width="15%">
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="idioma..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <b-tooltip class="onlyFilter" @click.stop :label="soloIdiomasFavoritos ? 'Click para todos los idiomas' : 'Click para solo idiomas favoritos'" position="is-left" dashed>
            <b-switch v-model="soloIdiomasFavoritos" @update:model-value="recargaDesdePrimeraPagina()" />
          </b-tooltip>
        </template>
        <template v-slot="props">
          <boton-filtro :valor="props.row.idioma" descripcion="el idioma" @filtrar="filtraPor('POR_IDIOMA', $event)"></boton-filtro>
          {{ props.row.idioma }}
        </template>
      </b-table-column>

      <b-table-column field="POR_GENERO" label="Géneros" searchable width="15%">
        <template #searchable="props">
          <b-input
            v-model="props.filters[props.column.field]"
            placeholder="genero..."
            icon-right="close-circle"
            icon-right-clickable
            @icon-right-click="limpiaFiltro(props)"
          />
        </template>
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <b-tooltip class="onlyFilter" @click.stop :label="soloGenerosFavoritos ? 'Click para todos los géneros' : 'Click para solo géneros favoritos'" position="is-left" dashed>
            <b-switch v-model="soloGenerosFavoritos" @update:model-value="recargaDesdePrimeraPagina()" />
          </b-tooltip>
        </template>
        <template v-slot="props">
          <span v-for="(genero, indice) in listaGeneros(props.row)" :key="genero" class="genero-calibre">
            <boton-filtro :valor="genero" descripcion="el género" @filtrar="filtraPor('POR_GENERO', $event)"></boton-filtro>{{ genero }}<span v-if="indice < listaGeneros(props.row).length - 1">, </span>
          </span>
        </template>
      </b-table-column>

      <b-table-column field="POR_PUNTUACION" label="Puntuación" sortable searchable centered width="10em">
        <template #searchable>
          <b-checkbox v-model="soloPuntuados" class="solo-puntuados" @update:model-value="recargaDesdePrimeraPagina()">Solo puntuados</b-checkbox>
        </template>
        <template v-slot="props">
          <div class="puntuacion">
            <b-rate
              :model-value="puntuacionPropia(props.row)"
              :max="5"
              size="is-small"
              @update:model-value="guardaPuntuacion(props.row, $event)"
            ></b-rate>
            <a
              v-if="puntuacionPropia(props.row) > 0"
              class="quitar-puntuacion"
              role="button"
              title="Quitar la puntuación"
              aria-label="Quitar la puntuación"
              @click.stop="guardaPuntuacion(props.row, 0)"
            ><b-icon pack="fa" icon="times" size="is-small"></b-icon></a>
          </div>
          <small v-if="props.row.puntuacionCalibre" class="puntuacion-calibre">Calibre: {{ props.row.puntuacionCalibre }} ★</small>
        </template>
      </b-table-column>

      <b-table-column field="POR_BIBLIOTECA" label="Biblioteca" sortable centered width="10%">
        <template v-slot:header="{ column }">
          {{ column.label }}
          <br/>
          <!-- .stop: el clic en el interruptor de la cabecera no debe ordenar la columna -->
          <b-tooltip class="onlyFilter" @click.stop :label="soloNoEnBiblioteca ? 'Click para mostrar también los que están en la biblioteca' : 'Click para mostrar solo los que no están en la biblioteca'" position="is-left" dashed>
            <b-switch v-model="soloNoEnBiblioteca" @update:model-value="recargaDesdePrimeraPagina()" />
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
      <template #detail="props">
        <div class="detalle-calibre">
          <p v-if="props.row.puntuacionCalibre"><strong>Puntuación en Calibre:</strong> {{ props.row.puntuacionCalibre }} ★</p>
          <div v-if="props.row.notasCalibre" class="notas-calibre">
            <strong>Notas de Calibre:</strong>
            <p>{{ props.row.notasCalibre }}</p>
          </div>
          <b-field label="Mis notas">
            <b-input
              type="textarea"
              :maxlength="longitudMaximaNotas"
              :model-value="notasEditadas(props.row)"
              @update:model-value="cambiaNotas(props.row, $event)"
            ></b-input>
          </b-field>
          <b-button type="is-primary" size="is-small" :loading="guardando[props.row.uuid]" @click="guardaNotas(props.row)">Guardar notas</b-button>
        </div>
      </template>
    </b-table>
  </section>
</template>

<script>
import axios from "axios";
import Bottleneck from "bottleneck";
import { EventBus } from "../event-bus";
import filtroPorColumna from "../mixins/filtro-por-columna";

// Ha de coincidir con DatosLibro.LONGITUD_MAXIMA_NOTAS del servidor
const LONGITUD_MAXIMA_NOTAS = 4000;

const limiter = new Bottleneck({
  maxConcurrent: 1,
  highWater: 1,
  strategy: Bottleneck.strategy.LEAK
});

export default {
  name: "libros-calibre",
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
      soloIdiomasFavoritos: false,
      soloGenerosFavoritos: false,
      soloPuntuados: false,
      longitudMaximaNotas: LONGITUD_MAXIMA_NOTAS,
      // Notas que se están editando y aún no se han guardado, por uuid
      borradoresNotas: {},
      // Libros cuyos datos se están guardando, por uuid
      guardando: {}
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
        filtro_genero: this.filterOnCriteria("POR_GENERO"),
        por_pagina: this.perPage,
        solo_no_en_biblioteca: this.soloNoEnBiblioteca,
        favoritos_autores: this.soloAutoresFavoritos,
        favoritos_idiomas: this.soloIdiomasFavoritos,
        favoritos_generos: this.soloGenerosFavoritos,
        solo_puntuados: this.soloPuntuados
      });

      this.loading = true;
      limiter.schedule(() => axios.get(`/librarian/calibre/libros?${params}`))
        .then(({ data }) => {
          this.data = data.results;
          this.borradoresNotas = {};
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
    // Con otro filtro o tamaño de página, la página actual puede quedar fuera de rango
    recargaDesdePrimeraPagina() {
      this.page = 1;
      this.loadAsyncData();
    },
    // Géneros (etiquetas de Calibre) del libro, separados por comas
    listaGeneros(row) {
      return (row.generos || "").split(",").map(genero => genero.trim()).filter(genero => genero);
    },
    datosPropios(row) {
      return row.datosPropios || {};
    },
    puntuacionPropia(row) {
      return this.datosPropios(row).puntuacion || 0;
    },
    notasEditadas(row) {
      const borrador = this.borradoresNotas[row.uuid];
      return borrador !== undefined ? borrador : this.datosPropios(row).notas || "";
    },
    cambiaNotas(row, notas) {
      this.borradoresNotas[row.uuid] = notas;
    },
    guardaPuntuacion(row, puntuacion) {
      this.guardaDatos(row, { puntuacion: puntuacion, notas: this.datosPropios(row).notas || null }, "Puntuación guardada.");
    },
    guardaNotas(row) {
      this.guardaDatos(row, { puntuacion: this.datosPropios(row).puntuacion || null, notas: this.notasEditadas(row) }, "Notas guardadas.");
    },
    /*
     * Guarda la puntuación y las notas propias de un libro. La petición sustituye
     * los datos anteriores, así que siempre se envían los dos.
     */
    guardaDatos(row, datos, mensaje) {
      this.guardando[row.uuid] = true;
      axios
        .put(`/librarian/calibre/libros/${encodeURIComponent(row.uuid)}/datos`, datos)
        .then(response => {
          row.datosPropios = response.status === 204 ? null : response.data;
          delete this.borradoresNotas[row.uuid];
          this.$buefy.notification.open({ type: "is-info", duration: 2000, message: mensaje, hasIcon: true });
        })
        .catch(error => {
          const detalle = error.response && error.response.data && error.response.data.message ? error.response.data.message : error;
          this.$buefy.notification.open({ type: "is-danger", duration: 5000, message: "Error guardando los datos del libro: " + detalle, hasIcon: true });
          console.error(error);
        })
        .finally(() => {
          this.guardando[row.uuid] = false;
        });
    },
  },
  watch: {
    // Han cambiado los favoritos: solo afecta a la tabla si se están filtrando
    lastupdate: function() {
      if (this.soloAutoresFavoritos || this.soloIdiomasFavoritos || this.soloGenerosFavoritos) {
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

<style>
.puntuacion {
  display: inline-flex;
  align-items: center;
}

.genero-calibre {
  white-space: nowrap;
}

.solo-puntuados {
  white-space: nowrap;
}

.quitar-puntuacion {
  margin-left: 0.25em;
  cursor: pointer;
}

.puntuacion-calibre {
  display: block;
  color: #7a7a7a;
}

.detalle-calibre .notas-calibre p {
  white-space: pre-line;
  margin-bottom: 1em;
}
</style>
