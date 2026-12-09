import 'buefy/dist/css/buefy.css'
import 'bootstrap/dist/css/bootstrap.css';
import '@mdi/font/css/materialdesignicons.css'
import 'metismenu/dist/metisMenu.css';
import 'font-awesome/css/font-awesome.css';

import './less/sb-admin-2.less';
import './less/librarian.less';

import 'jquery'
import 'jquery-ui-dist/jquery-ui'
import 'bootstrap/dist/js/bootstrap'
import 'metismenu/dist/metisMenu'
import './sb-admin-2'

import { createApp } from 'vue'
import Buefy from 'buefy'
import { createStore } from 'vuex'
import axios from "axios";

// El backend rechaza las peticiones que modifican el estado sin esta cabecera (protección CSRF)
axios.defaults.headers.common['X-Requested-With'] = 'XMLHttpRequest'

import sumarioBiblioteca from './vue/sumario-biblioteca.vue';
import navigationOption from './vue/navigation-option.vue';
import biblioteca from './vue/biblioteca.vue';
import librosCalibre from './vue/libros-calibre.vue';
import botonFiltro from './vue/boton-filtro.vue';
import listaAutores from './vue/lista-autores.vue';
import autores from './vue/autores.vue';
import generos from './vue/generos.vue';
import idiomas from './vue/idiomas.vue';
import graficos from './vue/graficos.vue';


const store = createStore({
  state: {
  currentTab: 'biblioteca',
  lastupdate: null,
  autorfilter: '',
  generofilter: '',
  idiomafilter: '',
  // Última petición de abrir una sección con su tabla filtrada por una columna
  peticionFiltro: null,
  buildVersion: null,
  latestVersion: null,
  calibreIntegration: false,
  eplReloadEnabled: false,
  miniaturasEnTabla: false,
  },
  getters: {
    miniaturasEnTabla (state) {
      return state.miniaturasEnTabla;
    }
  },
  mutations: {
    markUpdate (state) {
      state.lastupdate = new Date()
    },
    changeVersion (state,newBuildVersion) {
      state.buildVersion = newBuildVersion
    },
    changeLatestVersion (state,newLatestVersion) {
      state.latestVersion = newLatestVersion
    },
    changeTab (state,newTab) {
      state.currentTab = newTab
    },
    changeAutorFilter (state,newFilter) {
      state.autorfilter = newFilter
    },
    changeGeneroFilter (state,newFilter) {
      state.generofilter = newFilter
    },
    changeCalibreIntegration (state,integration) {
      state.calibreIntegration = integration
    },
    changeEplReloadEnabled (state,integration) {
      state.eplReloadEnabled = integration
    },
    changeMiniaturasEnTabla (state,newMiniaturasEnTabla) {
      state.miniaturasEnTabla = newMiniaturasEnTabla
    },
    changeIdiomaFilter (state,newFilter) {
      state.idiomafilter = newFilter
    },
    // Abre la sección indicada con su tabla filtrada por el valor de una columna
    pideFiltro (state, { seccion, campo, valor }) {
      state.peticionFiltro = { seccion, campo, valor, momento: Date.now() }
      state.currentTab = seccion
    }
  }
})

const app = createApp({
  methods: {
    salir(){
      console.log('Saliendo...')
          axios
          .post('/librarian/exit')
          .then(response => {
            console.log('Aplicación notificada, saliendo')
             this.$buefy.notification.open({
                 type: 'is-info'
                 , duration: 5000
                 , message:'La aplicación ha sido notificada, ya puede cerrar esta ventana.'
                 , hasIcon: true
             })
          })
         .catch(e => {
             this.$buefy.notification.open({
                 type: 'is-danger'
                 , duration: 5000
                 , message:'Error notificando aplicación: ' + e
                 , hasIcon: true
             })
             console.error(e)
         });
    }
  },
  mounted() {
    document.getElementById("loader").style.display = "none";
    document.getElementById("app").style.display = "block";
  }
})

app.use(store)
app.use(Buefy)

app.component('sumario-biblioteca', sumarioBiblioteca)
app.component('biblioteca', biblioteca)
app.component('libros-calibre', librosCalibre)
app.component('boton-filtro', botonFiltro)
app.component('lista-autores', listaAutores)
app.component('autores', autores)
app.component('generos', generos)
app.component('idiomas', idiomas)
app.component('graficos', graficos)
app.component('navigation-option', navigationOption)

app.mount('#app')
