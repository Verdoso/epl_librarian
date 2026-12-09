<template>
  <span class="lista-autores">
    <span v-for="(nombre, indice) in autoresVisibles" :key="indice"
      >{{ indice > 0 ? ' & ' : '' }}<boton-filtro :valor="nombre" descripcion="el autor" @filtrar="filtrar"></boton-filtro>{{ nombre }}</span>
    <b-tooltip v-if="recortado" :label="recorta(autor, 120)" type="is-light" position="is-bottom">...</b-tooltip>
  </span>
</template>

<script>
const SEPARADOR_AUTORES = " & ";

// Lista de autores de un libro, cada uno con su botón de filtro. Si es muy larga,
// muestra los autores que caben y el resto en un tooltip.
export default {
  name: "lista-autores",
  props: {
    autor: {
      type: String,
      default: ""
    },
    longitudMaxima: {
      type: Number,
      default: 45
    }
  },
  emits: ["filtrar"],
  computed: {
    autores() {
      return (this.autor || "")
        .split(SEPARADOR_AUTORES)
        .map(nombre => nombre.trim())
        .filter(nombre => nombre.length > 0);
    },
    autoresVisibles() {
      const visibles = [];
      let longitud = 0;
      for (const nombre of this.autores) {
        longitud += (visibles.length > 0 ? SEPARADOR_AUTORES.length : 0) + nombre.length;
        if (visibles.length > 0 && longitud > this.longitudMaxima) {
          break;
        }
        visibles.push(nombre);
      }
      return visibles;
    },
    recortado() {
      return this.autoresVisibles.length < this.autores.length;
    }
  },
  methods: {
    filtrar(nombre) {
      this.$emit("filtrar", nombre);
    },
    recorta(texto, longitud) {
      return texto.length > longitud ? texto.substr(0, longitud) + "..." : texto;
    }
  }
};
</script>
