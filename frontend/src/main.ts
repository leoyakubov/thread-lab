import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createRouter, createWebHashHistory, RouterView } from 'vue-router'
import App from './App.vue'
import { checkJvm } from './api'
import './style.css'
import { lessons, published } from './course'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', component: App },
    {
      path: `/level/:level(${published.map((_, i) => i).join('|')})/:section(theory|assessment)`,
      component: App,
    },
    { path: '/learn/:slug/:tab?', component: App },
    { path: '/project', component: App },
    { path: '/playground', component: App },
    {
      path: '/:pathMatch(.*)*',
      redirect: () => {
        const last = lessons.find((l) => l.slug === localStorage.getItem('last-lesson'))
        return '/learn/' + (last ?? lessons[0]).slug
      },
    },
  ],
  scrollBehavior: () => ({ top: 0 }),
})
// Start waking the demo while the visitor reads. Lessons never wait for the API.
if (import.meta.env.PROD && document.visibilityState === 'visible') {
  void checkJvm().catch(() => {})
}

createApp(RouterView).use(createPinia()).use(router).mount('#app')
