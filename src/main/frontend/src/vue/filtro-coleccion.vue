<template>
  <a
    v-if="coleccion"
    class="filtro-coleccion"
    role="button"
    :title="'Ver solo los libros de la colección ' + coleccion"
    :aria-label="'Filtrar por la colección ' + coleccion"
    @click.stop="$emit('filtrar', coleccion)"
  >
    <b-icon pack="fa" icon="filter" size="is-small"></b-icon>
  </a>
</template>

<script>
// Botón que pide filtrar la tabla por la colección indicada
export default {
  name: "filtro-coleccion",
  props: {
    coleccion: {
      type: String,
      default: null
    }
  },
  emits: ["filtrar"]
};
</script>

<style>
.filtro-coleccion {
  margin-right: 0.25em;
  cursor: pointer;
}
</style>
