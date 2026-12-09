// Bus de eventos entre componentes. Vue 3 ya no permite usar una instancia de Vue como bus,
// así que se mantiene la misma interfaz ($on, $off, $emit) con una implementación propia.
const suscriptores = new Map()

export const EventBus = {
  $on(evento, funcion) {
    if (!suscriptores.has(evento)) {
      suscriptores.set(evento, new Set())
    }
    suscriptores.get(evento).add(funcion)
  },
  $off(evento, funcion) {
    const funciones = suscriptores.get(evento)
    if (funciones) {
      funciones.delete(funcion)
    }
  },
  $emit(evento, datos) {
    const funciones = suscriptores.get(evento)
    if (funciones) {
      [...funciones].forEach(funcion => funcion(datos))
    }
  }
}
