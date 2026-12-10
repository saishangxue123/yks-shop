import { createRouter, createWebHistory } from 'vue-router'
import Home from './views/Home.vue'
import Detail from './views/Detail.vue'
import Cart from './views/Cart.vue'
import Checkout from './views/Checkout.vue'
import Orders from './views/Orders.vue'
import OrderDetail from './views/OrderDetail.vue'
import Coupons from './views/Coupons.vue'
import Agent from './views/Agent.vue'
import Login from './views/Login.vue'
import { mallLoggedIn } from './api'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: Home },
    { path: '/product/:id', component: Detail },
    { path: '/cart', component: Cart, meta: { auth: true } },
    { path: '/checkout', component: Checkout, meta: { auth: true } },
    { path: '/orders', component: Orders, meta: { auth: true } },
    { path: '/orders/:orderNo', component: OrderDetail, meta: { auth: true } },
    { path: '/coupons', component: Coupons, meta: { auth: true } },
    { path: '/agent', component: Agent, meta: { auth: true } },
    { path: '/login', component: Login }
  ]
})

router.beforeEach((to) => {
  if (to.meta.auth && !mallLoggedIn()) {
    return '/login?redirect=' + encodeURIComponent(to.fullPath)
  }
})

export default router
