// Bus d'esdeveniments entre components. Vue 3 ja no permet fer servir una instància de Vue com a bus,
// així que es manté la mateixa interfície ($on, $off, $emit) amb una implementació pròpia.
const subscriptors = new Map()

export const EventBus = {
  $on(esdeveniment, funcio) {
    if (!subscriptors.has(esdeveniment)) {
      subscriptors.set(esdeveniment, new Set())
    }
    subscriptors.get(esdeveniment).add(funcio)
  },
  $off(esdeveniment, funcio) {
    const funcions = subscriptors.get(esdeveniment)
    if (funcions) {
      funcions.delete(funcio)
    }
  },
  $emit(esdeveniment, dades) {
    const funcions = subscriptors.get(esdeveniment)
    if (funcions) {
      [...funcions].forEach(funcio => funcio(dades))
    }
  }
}
