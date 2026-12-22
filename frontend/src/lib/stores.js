import { defineStore } from 'pinia'
import { api } from './api'

/** Réglages publics de la boutique, chargés une fois. */
export const useShop = defineStore('shop', {
  state: () => ({ loaded: false, currency: 'USD', paymentsReady: true, demoPayments: false, settings: {}, categories: [], zones: [] }),
  getters: {
    /** Vente sur ordonnance : désactivée par défaut, à activer dans Admin > Réglages. */
    rx: (s) => s.settings.prescriptions === 'oui',
  },
  actions: {
    async load() {
      Object.assign(this, await api.get('/config'), { loaded: true })
    },
  },
})

export const useAuth = defineStore('auth', {
  state: () => ({ user: null, ready: null, favorites: new Set() }),
  getters: {
    isStaff: (s) => !!s.user && s.user.role !== 'CLIENT',
    isAdmin: (s) => s.user?.role === 'ADMIN',
  },
  actions: {
    /** Une seule vérification de session par visite. */
    init() {
      this.ready ||= api.get('/auth/me').then((r) => this.set(r.user)).catch(() => {})
      return this.ready
    },
    async set(user) {
      this.user = user
      this.favorites = new Set()
      if (user) {
        try { this.favorites = new Set((await api.get('/account/favorites')).map((p) => p.id)) } catch { /* secondaire */ }
      }
    },
    async login(form) { await this.set(await api.post('/auth/login', form)) },
    async register(form) { await this.set(await api.post('/auth/register', form)) },
    async logout() { await api.post('/auth/logout'); await this.set(null) },
    async toggleFavorite(id) {
      if (this.favorites.has(id)) { await api.del('/account/favorites/' + id); this.favorites.delete(id) }
      else { await api.put('/account/favorites/' + id); this.favorites.add(id) }
    },
  },
})

const KEY = 'fumira-panier'
function readCart() {
  try {
    const v = JSON.parse(localStorage.getItem(KEY))
    return Array.isArray(v) ? v.filter((i) => i && i.id && i.quantity > 0) : []
  } catch { return [] }
}

export const useCart = defineStore('cart', {
  state: () => ({ items: readCart(), promo: '' }),
  getters: {
    count: (s) => s.items.reduce((n, i) => n + i.quantity, 0),
    subtotal: (s) => s.items.reduce((n, i) => n + i.quantity * i.priceCents, 0),
    lines: (s) => s.items.map((i) => ({ productId: i.id, quantity: i.quantity })),
  },
  actions: {
    save() { try { localStorage.setItem(KEY, JSON.stringify(this.items)) } catch { /* navigation privée */ } },
    add(product, quantity = 1) {
      const line = this.items.find((i) => i.id === product.id)
      const max = Math.min(product.stock, 50)
      if (line) line.quantity = Math.min(line.quantity + quantity, max)
      else this.items.push({ ...product, quantity: Math.min(quantity, max) })
      this.save()
    },
    setQuantity(id, q) {
      const line = this.items.find((i) => i.id === id)
      if (line) line.quantity = Math.max(1, Math.min(q, line.stock, 50))
      this.save()
    },
    remove(id) { this.items = this.items.filter((i) => i.id !== id); this.save() },
    clear() { this.items = []; this.promo = ''; this.save() },
    /** Remet à jour prix et stock. Renvoie ce qui a changé, pour prévenir le client. */
    async refresh() {
      if (!this.items.length) return []
      const fresh = await api.get('/products/by-ids?ids=' + this.items.map((i) => i.id).join(','))
      const notes = []
      this.items = this.items.flatMap((i) => {
        const p = fresh.find((f) => f.id === i.id)
        if (!p || p.prescriptionRequired) { notes.push(`« ${i.name} » n'est plus en vente en ligne. Nous l'avons retiré.`); return [] }
        if (p.stock === 0) { notes.push(`« ${i.name} » est épuisé. Nous l'avons retiré.`); return [] }
        if (p.priceCents !== i.priceCents) notes.push(`Le prix de « ${p.name} » a changé.`)
        const quantity = Math.min(i.quantity, p.stock)
        if (quantity < i.quantity) notes.push(`« ${p.name} » : la quantité passe à ${quantity}, le stock restant.`)
        return [{ ...p, quantity }]
      })
      this.save()
      return notes
    },
  },
})

export const useToasts = defineStore('toasts', {
  state: () => ({ list: [], n: 0 }),
  actions: {
    push(text, opts = {}) {
      const t = { id: ++this.n, text, ...opts }
      this.list = [...this.list.slice(-2), t]
      setTimeout(() => this.close(t.id), opts.error ? 7000 : 4500)
    },
    error(e) { this.push(e.message || String(e), { error: true }) },
    close(id) { this.list = this.list.filter((t) => t.id !== id) },
  },
})
