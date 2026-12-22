import { useShop } from './stores'

export function money(cents, currency) {
  const c = currency || useShop().currency
  return new Intl.NumberFormat('fr-FR', { style: 'currency', currency: c, currencyDisplay: 'narrowSymbol' }).format((cents || 0) / 100)
}
export const date = (d) => (d ? new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' }).format(new Date(d)) : '')
export const dateTime = (d) => (d ? new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }).format(new Date(d)) : '')
export const plural = (n, one, many) => `${n} ${n > 1 ? many : one}`

export const STATUS = {
  EN_ATTENTE_PAIEMENT: ['En attente de paiement', 'attente'],
  PAYEE: ['Payée', 'ok'],
  EN_PREPARATION: ['En préparation', 'cours'],
  EXPEDIEE: ['En livraison', 'cours'],
  LIVREE: ['Livrée', 'ok'],
  ANNULEE: ['Annulée', 'non'],
  REMBOURSEE: ['Remboursée', 'non'],
}
export const RX_STATUS = {
  RECUE: ['À contrôler', 'attente'],
  VALIDEE: ['Validée', 'ok'],
  REFUSEE: ['Refusée', 'non'],
  REMISE: ['Remise au client', 'ok'],
}
