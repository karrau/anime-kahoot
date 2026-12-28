import { api } from './api'

export interface GameSnapshot {
  gameCode: string
  hostUserId: number | string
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
  userId: number
  score: number
}

export interface GameContext {
  gameId: number
  setView(html: string): void
  stopPoll(): void
  setPoll(handle: number): void
  renderHome(): void
}

export async function getGameSnapshot(gameId: number) {
  return api<GameSnapshot>(`/v1/game/${gameId}`)
}

export async function getCurrentRound(gameId: number) {
  return api<CurrentRound>(`/v1/game/${gameId}/round/current`)
}

export async function getLeaderboard(gameId: number) {
  return api<LeaderboardEntry[]>(`/v1/game/${gameId}/leaderboard`)
}
