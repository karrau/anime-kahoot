<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import {
  closeRound,
  createGame,
  getAnswerStatuses,
  getCurrentRound,
  getGameSnapshot,
  getLeaderboard,
  joinGame,
  listAnime,
  login,
  register,
  setApiToken,
  startGame,
  startNextRound,
  submitAnswer,
} from './api'
import type { AnimeOption, CurrentRound, GameSnapshot, LeaderboardEntry, PlayerAnswerStatus, RoundAnswerStatuses } from './api'
import { setupYouTube, stopYouTube } from './youtube'

type Screen = 'auth' | 'home' | 'create' | 'join' | 'host-lobby' | 'player-lobby' | 'host-round' | 'player-round' | 'leaderboard' | 'finished'

const screen = ref<Screen>('auth')
const token = ref<string | null>(localStorage.getItem('token'))
const currentUser = ref<string | null>(localStorage.getItem('user'))
const usernameInput = ref('')
const passwordInput = ref('')
const currentGameId = ref<number | null>(null)
const gameSnapshot = ref<GameSnapshot | null>(null)
const activeRound = ref<CurrentRound | null>(null)
const hostRound = ref<RoundAnswerStatuses['activeRound'] | null>(null)
const waitingForNextRound = ref(false)
const animeOptions = ref<AnimeOption[]>([])
const selectedAnimeIds = ref<number[]>([])
const maxPlayers = ref(4)
const gameCodeToJoin = ref('')
const answerText = ref('')
const answerFeedback = ref('')
const answerCorrect = ref<boolean | null>(null)
const answerStatuses = ref<PlayerAnswerStatus[]>([])
const leaderboard = ref<LeaderboardEntry[]>([])
const errorMessage = ref('')
const noticeMessage = ref('')
const busy = ref(false)

let pollHandle: number | null = null

const isRoundScreen = computed(() => screen.value === 'host-round' || screen.value === 'player-round')

function stopPolling() {
  if (pollHandle !== null) {
    window.clearInterval(pollHandle)
    pollHandle = null
  }
}

function navigate(nextScreen: Screen) {
  stopPolling()
  stopYouTube()
  errorMessage.value = ''
  noticeMessage.value = ''
  screen.value = nextScreen
}

function beginPolling(callback: () => void | Promise<void>) {
  stopPolling()
  pollHandle = window.setInterval(() => void callback(), 2000)
}

function setError(error: unknown, fallback: string) {
  errorMessage.value = error instanceof Error ? error.message : fallback
}

function clearSession() {
  token.value = null
  currentUser.value = null
  currentGameId.value = null
  localStorage.removeItem('token')
  localStorage.removeItem('user')
  setApiToken(null)
}

async function boot() {
  if (!token.value) return
  setApiToken(token.value)
  try {
    // This authenticated request also checks whether the saved token is still valid.
    await listAnime()
    navigate('home')
  } catch {
    clearSession()
    navigate('auth')
  }
}

async function handleLogin() {
  const username = usernameInput.value.trim()
  const password = passwordInput.value
  errorMessage.value = ''
  busy.value = true
  try {
    const result = await login(username, password)
    token.value = result.token
    currentUser.value = username
    setApiToken(result.token)
    localStorage.setItem('token', result.token)
    localStorage.setItem('user', username)
    navigate('home')
  } catch (error) {
    setError(error, 'Could not log in.')
  } finally {
    busy.value = false
  }
}

async function handleRegister() {
  const username = usernameInput.value.trim()
  const password = passwordInput.value
  errorMessage.value = ''
  noticeMessage.value = ''
  busy.value = true
  try {
    await register(username, password)
    noticeMessage.value = 'Account created. Log in with your new account.'
  } catch (error) {
    setError(error, 'Could not register.')
  } finally {
    busy.value = false
  }
}

function handleLogout() {
  stopPolling()
  stopYouTube()
  clearSession()
  navigate('auth')
}

async function openCreateGame() {
  navigate('create')
  selectedAnimeIds.value = []
  animeOptions.value = []
  busy.value = true
  try {
    animeOptions.value = await listAnime()
  } catch (error) {
    setError(error, 'Could not load anime titles.')
  } finally {
    busy.value = false
  }
}

async function handleCreateGame() {
  errorMessage.value = ''
  busy.value = true
  try {
    const result = await createGame(maxPlayers.value, selectedAnimeIds.value)
    currentGameId.value = result.gameId
    noticeMessage.value = `Share code ${result.gameCode} with players.`
    await openHostLobby()
  } catch (error) {
    setError(error, 'Could not create the game.')
  } finally {
    busy.value = false
  }
}

async function handleJoinGame() {
  errorMessage.value = ''
  busy.value = true
  try {
    const result = await joinGame(gameCodeToJoin.value.trim())
    currentGameId.value = result.gameId
    await openPlayerLobby()
  } catch (error) {
    setError(error, 'Could not join the game.')
  } finally {
    busy.value = false
  }
}

function requireGameId() {
  if (currentGameId.value === null) throw new Error('No active game.')
  return currentGameId.value
}

async function openHostLobby() {
  stopPolling()
  stopYouTube()
  try {
    gameSnapshot.value = await getGameSnapshot(requireGameId())
    screen.value = 'host-lobby'
    if (gameSnapshot.value.state === 'IN_PROGRESS') {
      await openHostRound()
      return
    }
    beginPolling(pollHostLobby)
  } catch (error) {
    setError(error, 'Could not load the game lobby.')
  }
}

async function pollHostLobby() {
  try {
    gameSnapshot.value = await getGameSnapshot(requireGameId())
    if (gameSnapshot.value.state === 'IN_PROGRESS') await openHostRound()
  } catch {
    // A brief polling error is retried on the next two-second interval.
  }
}

async function openPlayerLobby() {
  stopPolling()
  stopYouTube()
  try {
    gameSnapshot.value = await getGameSnapshot(requireGameId())
    screen.value = 'player-lobby'
    if (gameSnapshot.value.state === 'IN_PROGRESS') {
      await openPlayerRound()
      return
    }
    beginPolling(pollPlayerLobby)
  } catch (error) {
    setError(error, 'Could not load the game lobby.')
  }
}

async function pollPlayerLobby() {
  try {
    gameSnapshot.value = await getGameSnapshot(requireGameId())
    if (gameSnapshot.value.state === 'IN_PROGRESS') await openPlayerRound()
  } catch {
    // A brief polling error is retried on the next two-second interval.
  }
}

async function prepareRound(round: CurrentRound, role: 'host' | 'player') {
  stopYouTube()
  activeRound.value = round
  waitingForNextRound.value = false
  noticeMessage.value = ''
  answerFeedback.value = round.answerSubmitted ? 'Answer already submitted.' : ''
  answerCorrect.value = null
  answerText.value = ''
  screen.value = role === 'host' ? 'host-round' : 'player-round'
  await nextTick()
  if (round.openingUrl) void setupYouTube(round.openingUrl)
}

async function openHostRound() {
  stopPolling()
  stopYouTube()
  try {
    gameSnapshot.value = await getGameSnapshot(requireGameId())
    if (gameSnapshot.value.state === 'FINISHED') {
      await openLeaderboard()
      return
    }
    activeRound.value = null
    hostRound.value = null
    screen.value = 'host-round'
    await refreshHostRoundData()
    if (screen.value === 'host-round') beginPolling(pollHostRound)
  } catch (error) {
    setError(error, 'Could not load host game status.')
  }
}

async function openPlayerRound() {
  stopPolling()
  try {
    await prepareRound(await getCurrentRound(requireGameId()), 'player')
    beginPolling(pollPlayerRound)
  } catch (error) {
    await checkIfGameFinished('player', error)
  }
}

async function checkIfGameFinished(role: 'host' | 'player', roundError?: unknown) {
  const snapshot = await getGameSnapshot(requireGameId()).catch(() => null)
  if (snapshot?.state === 'FINISHED') {
    if (role === 'host') await openLeaderboard()
    else navigate('finished')
    return
  }
  if (
    role === 'player' &&
    roundError instanceof Error &&
    roundError.message.includes('Active round not found')
  ) {
    waitingForNextRound.value = true
    errorMessage.value = ''
    noticeMessage.value = 'The round is over. Waiting for the host to start the next round.'
    screen.value = 'player-round'
    beginPolling(pollPlayerRound)
    return
  }
  setError(roundError, 'Could not load the current round.')
  if (screen.value === 'host-lobby') beginPolling(pollHostLobby)
  if (screen.value === 'player-lobby') beginPolling(pollPlayerLobby)
}

async function refreshHostRoundData() {
  const id = requireGameId()
  const [statusesResult, scoresResult] = await Promise.allSettled([
    getAnswerStatuses(id),
    getLeaderboard(id),
  ])

  if (scoresResult.status === 'fulfilled') leaderboard.value = scoresResult.value
  else setError(scoresResult.reason, 'Could not refresh the leaderboard.')

  if (statusesResult.status === 'fulfilled') {
    hostRound.value = statusesResult.value.activeRound
    answerStatuses.value = statusesResult.value.statuses
    noticeMessage.value = ''
    return
  }

  const snapshot = await getGameSnapshot(id).catch(() => null)
  if (snapshot?.state === 'FINISHED') {
    await openLeaderboard()
  } else if (statusesResult.reason instanceof Error && statusesResult.reason.message.includes('Active round not found')) {
    noticeMessage.value = 'The round is closed. Use Next round to continue.'
  } else {
    setError(statusesResult.reason, 'Could not refresh player answer status.')
  }
}

async function pollHostRound() {
  if (screen.value === 'host-round') await refreshHostRoundData()
}

async function pollPlayerRound() {
  try {
    const round = await getCurrentRound(requireGameId())
    if (screen.value !== 'player-round') return
    if (activeRound.value?.roundId !== round.roundId) await prepareRound(round, 'player')
    else activeRound.value = round
  } catch (error) {
    await checkIfGameFinished('player', error)
  }
}

async function handleStartGame() {
  busy.value = true
  errorMessage.value = ''
  try {
    await startGame(requireGameId())
    await openHostRound()
  } catch (error) {
    setError(error, 'Could not start the game.')
  } finally {
    busy.value = false
  }
}

async function handleNextRound() {
  busy.value = true
  errorMessage.value = ''
  try {
    try {
      await closeRound(requireGameId())
    } catch {
      // The timer may have closed this round already; still ask the backend to advance.
    }
    await startNextRound(requireGameId())
    await openHostRound()
  } catch (error) {
    const snapshot = await getGameSnapshot(requireGameId()).catch(() => null)
    if (snapshot?.state === 'FINISHED') await openLeaderboard()
    else setError(error, 'Could not advance to the next round.')
  } finally {
    busy.value = false
  }
}

async function handleSubmitAnswer() {
  answerFeedback.value = ''
  errorMessage.value = ''
  busy.value = true
  try {
    const result = await submitAnswer(requireGameId(), answerText.value)
    answerCorrect.value = result.correct
    answerFeedback.value = result.correct ? `Correct! +${result.awardedPoints} points.` : 'That answer was not correct.'
    if (activeRound.value) activeRound.value.answerSubmitted = true
  } catch (error) {
    answerCorrect.value = false
    answerFeedback.value = error instanceof Error ? error.message : 'Could not submit the answer.'
  } finally {
    busy.value = false
  }
}

async function openLeaderboard() {
  stopPolling()
  stopYouTube()
  errorMessage.value = ''
  screen.value = 'leaderboard'
  try {
    leaderboard.value = await getLeaderboard(requireGameId())
  } catch (error) {
    setError(error, 'Could not load the leaderboard.')
  }
}

function returnHome() {
  currentGameId.value = null
  gameSnapshot.value = null
  activeRound.value = null
  navigate('home')
}

onMounted(() => void boot())
onUnmounted(() => {
  stopPolling()
  stopYouTube()
})
</script>

<template>
  <main class="app">
    <header class="app-header">
      <h1>Anime Guesser</h1>
      <span v-if="currentUser">Signed in as {{ currentUser }}</span>
    </header>

    <p v-if="noticeMessage" class="message" role="status">{{ noticeMessage }}</p>
    <p v-if="errorMessage" class="message error" role="alert">{{ errorMessage }}</p>

    <section v-if="screen === 'auth'" class="screen">
      <h2>Sign in or register</h2>
      <form class="form" @submit.prevent="handleLogin">
        <label for="username">Username</label>
        <input id="username" v-model="usernameInput" name="username" autocomplete="username" required />
        <label for="password">Password</label>
        <input id="password" v-model="passwordInput" name="password" type="password" autocomplete="current-password" required />
        <div class="actions">
          <button type="submit" :disabled="busy">Login</button>
          <button type="button" :disabled="busy" @click="handleRegister">Register</button>
        </div>
      </form>
    </section>

    <section v-else-if="screen === 'home'" class="screen">
      <h2>Home</h2>
      <p>Choose how you want to play.</p>
      <div class="actions">
        <button type="button" @click="openCreateGame">Create game</button>
        <button type="button" @click="navigate('join')">Join game</button>
        <button type="button" @click="handleLogout">Logout</button>
      </div>
    </section>

    <section v-else-if="screen === 'create'" class="screen">
      <h2>Create a game</h2>
      <form class="form" @submit.prevent="handleCreateGame">
        <label for="max-players">Maximum players</label>
        <input id="max-players" v-model.number="maxPlayers" type="number" min="2" max="100" required />
        <fieldset>
          <legend>Anime for this game</legend>
          <p v-if="busy && animeOptions.length === 0">Loading titles…</p>
          <p v-else-if="animeOptions.length === 0">No anime titles available.</p>
          <label v-for="anime in animeOptions" :key="anime.id" class="checkbox-label">
            <input v-model="selectedAnimeIds" type="checkbox" :value="anime.id" />
            {{ anime.name }}
          </label>
        </fieldset>
        <div class="actions">
          <button type="submit" :disabled="busy">Create</button>
          <button type="button" @click="returnHome">Back</button>
        </div>
      </form>
    </section>

    <section v-else-if="screen === 'join'" class="screen">
      <h2>Join a game</h2>
      <form class="form" @submit.prevent="handleJoinGame">
        <label for="game-code">Four-digit game code</label>
        <input id="game-code" v-model="gameCodeToJoin" inputmode="numeric" maxlength="4" required />
        <div class="actions">
          <button type="submit" :disabled="busy">Join</button>
          <button type="button" @click="returnHome">Back</button>
        </div>
      </form>
    </section>

    <section v-else-if="screen === 'host-lobby' || screen === 'player-lobby'" class="screen">
      <h2>Lobby</h2>
      <p>Game code: <strong>{{ gameSnapshot?.gameCode }}</strong></p>
      <p>Players: {{ gameSnapshot?.joinedPlayers }} / {{ gameSnapshot?.maxPlayers }}</p>
      <p>State: {{ gameSnapshot?.state }}</p>
      <p v-if="screen === 'host-lobby' && (gameSnapshot?.joinedPlayers ?? 0) === 0">At least one player must join before you can start the game.</p>
      <p v-if="screen === 'player-lobby'">Waiting for the host to start the game…</p>
      <div class="actions">
        <button v-if="screen === 'host-lobby'" type="button" :disabled="busy || (gameSnapshot?.joinedPlayers ?? 0) === 0" @click="handleStartGame">Start game</button>
        <button type="button" @click="screen === 'host-lobby' ? openHostLobby() : openPlayerLobby()">Refresh</button>
        <button type="button" @click="returnHome">Back</button>
      </div>
    </section>

    <section v-else-if="screen === 'player-round' && waitingForNextRound" class="screen">
      <h2>Waiting for next round</h2>
      <p>The previous round has ended. Waiting for the host to continue.</p>
    </section>

    <section v-else-if="isRoundScreen" class="screen">
      <h2>{{ screen === 'host-round' ? (hostRound ? `Round ${hostRound.roundNumber}` : 'Game in progress') : `Round ${activeRound?.roundNumber}` }}</h2>
      <p v-if="screen === 'player-round'">Points: {{ activeRound?.points }}</p>
      <p v-if="screen === 'player-round'">Ends: {{ activeRound?.endsAt || '—' }}</p>
      <p v-if="screen === 'player-round'">Status: {{ activeRound?.status }}</p>

      <template v-if="screen === 'player-round' && activeRound?.openingUrl">
        <div class="audio-controls" aria-label="Opening music controls">
          <button id="start-btn" type="button" hidden>▶ Start music</button>
          <button id="restart-btn" type="button">⟲ Restart</button>
          <button id="resume-btn" type="button">▶ Resume</button>
          <button id="pause-btn" type="button">⏸ Pause</button>
        </div>
        <div id="player" aria-hidden="true"></div>
      </template>
      <p v-else-if="screen === 'player-round'">No music video is available for this round.</p>

      <form v-if="screen === 'player-round'" class="form answer-form" @submit.prevent="handleSubmitAnswer">
        <label for="answer">Your answer</label>
        <input id="answer" v-model="answerText" :disabled="activeRound?.answerSubmitted || busy" required />
        <button type="submit" :disabled="activeRound?.answerSubmitted || busy">Submit answer</button>
        <p v-if="answerFeedback" role="status" :class="{ error: answerCorrect === false }">{{ answerFeedback }}</p>
      </form>

      <template v-if="screen === 'host-round'">
        <p>Use player answer status to decide when to advance.</p>
        <div class="actions">
          <button type="button" :disabled="busy" @click="handleNextRound">Next round</button>
        </div>
        <section class="data-section" aria-live="polite">
          <h3>Player answers ({{ answerStatuses.filter((player) => player.answered).length }} / {{ answerStatuses.length }})</h3>
          <p>“Waiting” means the player has not submitted an answer for this round yet. Status refreshes every 2 seconds.</p>
          <ul>
            <li v-for="player in answerStatuses" :key="player.username">{{ player.username }}: {{ player.answered ? 'Answered' : 'Waiting' }}</li>
          </ul>
        </section>
        <section class="data-section">
          <h3>Leaderboard</h3>
          <ol>
            <li v-for="entry in leaderboard" :key="entry.username">{{ entry.username }}: {{ entry.score }}</li>
          </ol>
        </section>
      </template>
    </section>

    <section v-else-if="screen === 'leaderboard'" class="screen">
      <h2>Leaderboard</h2>
      <ol>
        <li v-for="entry in leaderboard" :key="entry.username">{{ entry.username }}: {{ entry.score }}</li>
      </ol>
      <div class="actions">
        <button type="button" @click="returnHome">Back to home</button>
      </div>
    </section>

    <section v-else-if="screen === 'finished'" class="screen">
      <h2>Game finished</h2>
      <p>Thanks for playing!</p>
      <button type="button" @click="returnHome">Back to home</button>
    </section>
  </main>
</template>
