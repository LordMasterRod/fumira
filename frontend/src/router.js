import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from './lib/stores'

const page = (path, name, load, title, meta = {}) => ({ path, name, component: load, meta: { title, ...meta } })

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: (to, from, saved) => saved || (to.hash ? { el: to.hash } : to.path === from.path ? undefined : { top: 0 }),
  routes: [
    page('/', 'home', () => import('./views/Home.vue'), 'Thés, soins et produits de la terre'),
    page('/boutique/:cat?', 'shop', () => import('./views/Shop.vue'), 'Boutique'),
    page('/produit/:slug', 'product', () => import('./views/Product.vue'), 'Produit'),
    page('/panier', 'cart', () => import('./views/Cart.vue'), 'Panier'),
    page('/commander', 'checkout', () => import('./views/Checkout.vue'), 'Commander'),
    page('/commande/:token', 'order', () => import('./views/Order.vue'), 'Votre commande'),
    page('/paiement-demo/:token', 'demo', () => import('./views/DemoPay.vue'), 'Paiement de démonstration'),
    page('/suivi', 'track', () => import('./views/Track.vue'), 'Suivre une commande'),
    page('/ordonnance/:slug', 'prescription', () => import('./views/Prescription.vue'), 'Envoyer une ordonnance'),
    page('/connexion', 'login', () => import('./views/Login.vue'), 'Connexion'),
    page('/mot-de-passe-oublie', 'forgot', () => import('./views/Forgot.vue'), 'Mot de passe oublié'),
    page('/reinitialiser', 'reset', () => import('./views/Forgot.vue'), 'Nouveau mot de passe'),
    page('/compte', 'account', () => import('./views/Account.vue'), 'Mon compte', { auth: true }),
    page('/a-propos', 'about', () => import('./views/About.vue'), 'À propos'),
    page('/aide', 'help', () => import('./views/Help.vue'), 'Livraison et aide'),
    page('/contact', 'contact', () => import('./views/Contact.vue'), 'Contact'),
    page('/informations/:doc', 'legal', () => import('./views/Legal.vue'), 'Informations légales'),
    {
      path: '/admin', component: () => import('./views/admin/AdminLayout.vue'), meta: { staff: true, title: 'Administration' },
      children: [
        page('', 'a-home', () => import('./views/admin/Dashboard.vue'), 'Tableau de bord', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('commandes', 'a-orders', () => import('./views/admin/OrdersList.vue'), 'Commandes', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('commandes/:id', 'a-order', () => import('./views/admin/OrderEdit.vue'), 'Commande', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('produits', 'a-products', () => import('./views/admin/ProductsList.vue'), 'Produits', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('produits/:id', 'a-product', () => import('./views/admin/ProductEdit.vue'), 'Produit', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('gestion/:kind(rayons|livraison|promos)', 'a-crud', () => import('./views/admin/Crud.vue'), 'Gestion', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('ordonnances', 'a-rx', () => import('./views/admin/Prescriptions.vue'), 'Ordonnances', { roles: ['ADMIN', 'PHARMACIEN'] }),
        page('avis', 'a-reviews', () => import('./views/admin/Reviews.vue'), 'Avis', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('messages', 'a-messages', () => import('./views/admin/Messages.vue'), 'Messages', { roles: ['ADMIN', 'GESTIONNAIRE'] }),
        page('comptes', 'a-users', () => import('./views/admin/Users.vue'), 'Comptes', { roles: ['ADMIN'] }),
        page('reglages', 'a-settings', () => import('./views/admin/Settings.vue'), 'Réglages', { roles: ['ADMIN'] }),
        page('journal', 'a-audit', () => import('./views/admin/Audit.vue'), 'Journal', { roles: ['ADMIN'] }),
      ],
    },
    page('/:rest(.*)*', 'missing', () => import('./views/Missing.vue'), 'Page introuvable'),
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuth()
  const first = auth.init()
  if (!to.matched.some((r) => r.meta.auth || r.meta.staff)) return true
  await first
  if (!auth.user) return { name: 'login', query: { suite: to.fullPath } }
  if (to.meta.staff && !auth.isStaff) return { name: 'account' }
  if (to.meta.roles && !to.meta.roles.includes(auth.user.role)) return { name: auth.user.role === 'PHARMACIEN' ? 'a-rx' : 'a-home' }
  return true
})
router.afterEach((to) => { document.title = `${to.meta.title} | Fumira nature` })

export default router
