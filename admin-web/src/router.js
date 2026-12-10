import { createRouter, createWebHistory } from 'vue-router'
import AdminLayout from './layout/AdminLayout.vue'
import Login from './views/Login.vue'
import Dashboard from './views/Dashboard.vue'
import Category from './views/Category.vue'
import Product from './views/Product.vue'
import StockLog from './views/StockLog.vue'
import Order from './views/Order.vue'
import Coupon from './views/Coupon.vue'
import CouponIssue from './views/CouponIssue.vue'
import Promotion from './views/Promotion.vue'
import PurchaseLimit from './views/PurchaseLimit.vue'
import TimedSale from './views/TimedSale.vue'
import Freight from './views/Freight.vue'
import { adminLoggedIn } from './api'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login },
    {
      path: '/',
      component: AdminLayout,
      redirect: '/dashboard',
      children: [
        { path: 'dashboard', component: Dashboard, meta: { title: '概览' } },
        { path: 'category', component: Category, meta: { title: '类目' } },
        { path: 'product', component: Product, meta: { title: '商品列表' } },
        { path: 'stock-log', component: StockLog, meta: { title: '库存明细' } },
        { path: 'freight', component: Freight, meta: { title: '运费模板' } },
        { path: 'order', component: Order, meta: { title: '订单列表' } },
        { path: 'coupon', component: Coupon, meta: { title: '优惠券管理' } },
        { path: 'coupon-issue', component: CouponIssue, meta: { title: '发券管理' } },
        { path: 'promotion', component: Promotion, meta: { title: '单品直降' } },
        { path: 'purchase-limit', component: PurchaseLimit, meta: { title: '限购' } },
        { path: 'timed-sale', component: TimedSale, meta: { title: '限时开售' } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  if (to.path !== '/login' && !adminLoggedIn()) return '/login'
})

export default router
