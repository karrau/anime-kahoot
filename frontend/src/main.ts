import './style.css'
import { api, setToken } from './api'
import type { GameContext } from './game-state'
import { renderHostLobby } from './game/host-view'
import { renderPlayerLobby } from './game/player-view'
import { stopYouTube } from './youtube'

let token: string | null = localStorage.getItem('token')
let currentGameId: number | null = null
let pollHandle: number | null = null
let currentUser: string | null = localStorage.getItem('user')

function setView(html: string) {
  stopYouTube()
  document.querySelector<HTMLDivElement>('#app')!.innerHTML = html
}

function stopPoll() {
  if (pollHandle !== null) { clearInterval(pollHandle); pollHandle = null }
}

function setPoll(handle: number) {
  stopPoll()
  pollHandle = handle
}

function gameContext(): GameContext {
  if (currentGameId === null) throw new Error('No active game')
  return { gameId: currentGameId, setView, stopPoll, setPoll, renderHome }
}

function renderAuth() {
  setView(`<section id="center"><h1>Anime Guesser</h1><div style="display:flex;gap:12px;flex-direction:column;width:280px"><input id="u" placeholder="username"/><input id="p" type="password" placeholder="password"/><div style="display:flex;gap:8px"><button id="login">Login</button><button id="reg">Register</button></div><div id="msg" style="color:red"></div></div></section>`)
  document.querySelector('#login')!.addEventListener('click', async () => {
    const username = document.querySelector<HTMLInputElement>('#u')!.value
    const password = document.querySelector<HTMLInputElement>('#p')!.value
    try {
      const result = await api<{ token: string }>('/login', { method: 'POST', body: JSON.stringify({ username, password }) })
      token = result.token; setToken(token); currentUser = username
      localStorage.setItem('token', token); localStorage.setItem('user', username)
      renderHome()
    } catch (error: any) { document.querySelector('#msg')!.textContent = error.message }
  })
  document.querySelector('#reg')!.addEventListener('click', async () => {
    const username = document.querySelector<HTMLInputElement>('#u')!.value
    const password = document.querySelector<HTMLInputElement>('#p')!.value
    try { await api('/register', { method: 'POST', body: JSON.stringify({ username, password }) }); document.querySelector('#msg')!.textContent = 'registered, now login' }
    catch (error: any) { document.querySelector('#msg')!.textContent = error.message }
  })
}

function renderHome() {
  stopPoll()
  currentGameId = null
  setView(`<section id="center"><h1>Hi ${currentUser ?? ''}</h1><div style="display:flex;gap:12px"><button id="create">Create game</button><button id="join">Join game</button></div><button id="logout" style="margin-top:16px">Logout</button></section>`)
  document.querySelector('#create')!.addEventListener('click', () => void renderCreate())
  document.querySelector('#join')!.addEventListener('click', renderJoin)
  document.querySelector('#logout')!.addEventListener('click', () => { token = null; currentUser = null; setToken(null); localStorage.clear(); renderAuth() })
}

async function renderCreate() {
  let animes: { id: number; name: string }[] = []
  try { animes = await api('/v1/anime') } catch { /* Show form even when anime list cannot load. */ }
  const checks = animes.map(anime => `<label style="display:block"><input type="checkbox" value="${anime.id}" class="anime-cb"/> ${anime.name}</label>`).join('')
  setView(`<section id="center"><h2>Create game</h2><div style="display:flex;gap:8px;flex-direction:column;width:320px"><input id="maxp" type="number" placeholder="max players" value="4"/><div>${checks}</div><button id="doCreate">Create</button><div id="msg" style="color:red"></div></div><button id="back">Back</button></section>`)
  document.querySelector('#back')!.addEventListener('click', renderHome)
  document.querySelector('#doCreate')!.addEventListener('click', async () => {
    const maxPlayers = Number(document.querySelector<HTMLInputElement>('#maxp')!.value)
    const animeIds = Array.from(document.querySelectorAll<HTMLInputElement>('.anime-cb:checked')).map(input => Number(input.value))
    try {
      const result = await api<{ gameId: number; gameCode: string }>('/v1/game/create', { method: 'POST', body: JSON.stringify({ maxPlayers, animeIds }) })
      currentGameId = result.gameId; alert('Game code: ' + result.gameCode); await renderHostLobby(gameContext())
    } catch (error: any) { document.querySelector('#msg')!.textContent = error.message }
  })
}

function renderJoin() {
  setView(`<section id="center"><h2>Join game</h2><div style="display:flex;gap:8px;flex-direction:column;width:240px"><input id="code" placeholder="4-digit code" maxlength="4"/><button id="doJoin">Join</button><div id="msg" style="color:red"></div></div><button id="back">Back</button></section>`)
  document.querySelector('#back')!.addEventListener('click', renderHome)
  document.querySelector('#doJoin')!.addEventListener('click', async () => {
    const gameCode = document.querySelector<HTMLInputElement>('#code')!.value
    try {
      const result = await api<{ gameId: number }>('/v1/game/join', { method: 'POST', body: JSON.stringify({ gameCode }) })
      currentGameId = result.gameId; await renderPlayerLobby(gameContext())
    } catch (error: any) { document.querySelector('#msg')!.textContent = error.message }
  })
}

async function boot() {
  if (token) {
    setToken(token)
    try { await api('/v1/anime'); renderHome(); return }
    catch { token = null; setToken(null); localStorage.removeItem('token') }
  }
  renderAuth()
}

void boot()
