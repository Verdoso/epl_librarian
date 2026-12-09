<template>
  <a
    v-if="valor"
    class="boton-filtro"
    role="button"
    :title="titulo || 'Ver solo los libros de ' + descripcion + ' ' + valor"
    :aria-label="'Filtrar por ' + descripcion + ' ' + valor"
    @click.stop="$emit('filtrar', valor)"
  >
    <b-icon pack="fa" icon="filter" size="is-small"></b-icon>
  </a>
</template>

<script>
// Botón que pide filtrar la tabla por el valor indicado (una colección, un autor...)
export default {
  name: "boton-filtro",
  props: {
    valor: {
      type: String,
      default: null
    },
    // Qué es el valor, con artículo: "la colección", "el autor"
    descripcion: {
      type: String,
      required: true
    },
    // Texto de ayuda que sustituye al que se forma con la descripción
    titulo: {
      type: String,
      default: null
    }
  },
  emits: ["filtrar"]
};
</script>

<style>
.boton-filtro {
  margin-right: 0.25em;
  cursor: pointer;
}
</style>
