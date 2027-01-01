import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createRouter, createWebHashHistory, RouterView } from 'vue-router'
import App from './App.vue'
import './style.css'
import { lessons } from './course'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', component: App },
    { path: '/learn/:slug/:tab?', component: App },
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
createApp(RouterView).use(createPinia()).use(router).mount('#app')
