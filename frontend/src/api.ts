/**
 * Backend API calls live in this file so the demo's network flow is easy to find.
 * Vite forwards /api to the Spring backend at http://localhost:8080.
 */
export const API_BASE = '/api'

let bearerToken: string | null = localStorage.getItem('token')

export function setApiToken(token: string | null) {
  bearerToken = token
}

/** Shared fetch wrapper: JSON request/response handling and the logged-in bearer token. */
async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set('Content-Type', 'application/json')
  if (bearerToken) headers.set('Authorization', `Bearer ${bearerToken}`)

  const response = await fetch(API_BASE + path, { ...options, headers })
  if (!response.ok) {
    const responseText = await response.text().catch(() => '')
    let body: { error?: string; message?: string; errors?: { field?: string; message?: string }[] } = {}
    try {
      body = JSON.parse(responseText)
    } catch {
      body = { error: responseText }
    }
    const validationErrors = Array.isArray(body?.errors)
      ? body.errors.map((error: { field?: string; message?: string }) => `${error.field ?? 'Request'}: ${error.message ?? 'invalid'}`).join(', ')
      : ''
    throw new Error(body?.error || body?.message || validationErrors || `${response.status} ${response.statusText}`)
  }

  if (response.status === 204 || response.headers.get('content-length') === '0') return null as T
  const contentType = response.headers.get('content-type') ?? ''
  if (contentType.includes('application/json')) return await response.json() as T
  return await response.text() as T
}

export interface AnimeOption {
  id: number
  name: string
}

export interface CreateGameResult {
  gameId: number
  gameCode: string
}

export interface GameSnapshot {
  gameCode: string
  hostUserId?: number | string
  joinedPlayers: number
  maxPlayers: number
  state: string
}

export interface CurrentRound {
  roundId: number
  roundNumber: number
  points: number
  status: string
  endsAt?: string | null
  openingUrl?: string | null
  answerSubmitted: boolean
}

export interface LeaderboardEntry {
  username: string
  score: number
}

export interface PlayerAnswerStatus {
  username: string
  answered: boolean
}

export interface RoundAnswerStatuses {
  activeRound: {
    id: number
    roundNumber: number
    status: string
  }
  statuses: PlayerAnswerStatus[]
}

export interface AnswerResult {
  correct: boolean
  awardedPoints: number
}

/** POST /v1/register — create an account from username and password. */
export function register(username: string, password: string) {
  return request<void>('/v1/register', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  })
}

/** POST /v1/login — authenticate and return a JWT for later API calls. */
export function login(username: string, password: string) {
  return request<{ token: string }>('/v1/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  })
}

/** GET /v1/anime — list the titles a host can include in a new game. */
export function listAnime() {
  return request<AnimeOption[]>('/v1/anime')
}

/** POST /v1/game/create — create a lobby with a player limit and selected anime IDs. */
export function createGame(maxPlayers: number, animeIds: number[]) {
  return request<CreateGameResult>('/v1/game/create', {
    method: 'POST',
    body: JSON.stringify({ maxPlayers, animeIds }),
  })
}

/** POST /v1/game/join — join the open lobby identified by its four-digit code. */
export function joinGame(gameCode: string) {
  return request<{ gameId: number }>('/v1/game/join', {
    method: 'POST',
    body: JSON.stringify({ gameCode }),
  })
}

/** GET /v1/game/{id} — read lobby state and player counts; polled while waiting. */
export function getGameSnapshot(gameId: number) {
  return request<GameSnapshot>(`/v1/game/${gameId}`)
}

/** GET /v1/game/{id}/round/current — read the active round and opening video. */
export function getCurrentRound(gameId: number) {
  return request<CurrentRound>(`/v1/game/${gameId}/round/current`)
}

/** GET /v1/game/{id}/leaderboard — read players' scores, highest score first. */
export function getLeaderboard(gameId: number) {
  return request<LeaderboardEntry[]>(`/v1/game/${gameId}/leaderboard`)
}

/** GET /v1/game/{id}/round/current/answers — host view of who answered this round. */
export function getAnswerStatuses(gameId: number) {
  return request<RoundAnswerStatuses>(`/v1/game/${gameId}/round/current/answers`)
}

/** POST /v1/game/{id}/start — host starts the lobby and its first round. */
export function startGame(gameId: number) {
  return request<void>(`/v1/game/${gameId}/start`, { method: 'POST' })
}

/** POST /v1/game/{id}/round/close — host closes the current round early. */
export function closeRound(gameId: number) {
  return request<void>(`/v1/game/${gameId}/round/close`, { method: 'POST' })
}

/** POST /v1/game/{id}/round/next — host activates the next round or ends the game. */
export function startNextRound(gameId: number) {
  return request<void>(`/v1/game/${gameId}/round/next`, { method: 'POST' })
}

/** POST /v1/game/{id}/answer — submit this player's answer for the active round. */
export function submitAnswer(gameId: number, answerText: string) {
  return request<AnswerResult>(`/v1/game/${gameId}/answer`, {
    method: 'POST',
    body: JSON.stringify({ answerText }),
  })
}
