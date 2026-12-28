import { api } from '../api'
import { getCurrentRound, getGameSnapshot, type GameContext } from '../game-state'
import { setupYouTube } from '../youtube'

let roundId: number | null = null

export async function renderPlayerLobby(ctx: GameContext) {
  ctx.stopPoll()
  const snapshot = await getGameSnapshot(ctx.gameId)
  ctx.setView(`<section id="center"><h2>Lobby</h2><p>Code: <b id="lobby-code">${snapshot.gameCode}</b></p><p>Players: <b id="lobby-players">${snapshot.joinedPlayers}</b>/${snapshot.maxPlayers}</p><p>State: <b id="lobby-state">${snapshot.state}</b></p><p style="color:#666">Waiting for host to start...</p><button id="refresh">Refresh</button><button id="back">Back</button></section>`)
  document.querySelector('#back')!.addEventListener('click', () => { ctx.stopPoll(); ctx.renderHome() })
  document.querySelector('#refresh')!.addEventListener('click', () => renderPlayerLobby(ctx))
  const poll = window.setInterval(async () => {
    try {
      const state = await getGameSnapshot(ctx.gameId)
      if (state.state === 'IN_PROGRESS') { ctx.stopPoll(); await renderPlayerRound(ctx) }
      else {
        const players = document.querySelector('#lobby-players')
        const status = document.querySelector('#lobby-state')
        if (players) players.textContent = String(state.joinedPlayers)
        if (status) status.textContent = state.state
      }
    } catch { /* Retry on next poll. */ }
  }, 2000)
  ctx.setPoll(poll)
}

export async function renderPlayerRound(ctx: GameContext) {
  ctx.stopPoll()
  try {
    const round = await getCurrentRound(ctx.gameId)
    roundId = round.roundId
    ctx.setView(`<section id="center"><h2>Round ${round.roundNumber}</h2>${round.openingUrl ? `<div class="audio-controls" aria-label="Vooru muusika juhtnupud"><button id="start-btn" type="button" hidden>▶ Alusta muusikat</button><button id="restart-btn" type="button">⟲ Korda</button><button id="resume-btn" type="button">▶ Jätka</button><button id="pause-btn" type="button">⏸ Paus</button></div><div id="player" aria-hidden="true"></div>` : '<p>Vooru muusikavideo puudub.</p>'}<p>Points: ${round.points} | Ends: ${round.endsAt ?? ''}</p><p>Status: ${round.status}</p><div id="answer-area"><input id="ans" placeholder="your answer" ${round.answerSubmitted ? 'disabled' : ''}/><button id="submit" ${round.answerSubmitted ? 'disabled' : ''}>Submit</button></div><div id="feedback"></div></section>`)
    if (round.openingUrl) void setupYouTube(round.openingUrl)
    document.querySelector('#submit')!.addEventListener('click', async () => {
      const answerText = document.querySelector<HTMLInputElement>('#ans')!.value
      try {
        const result: any = await api(`/v1/game/${ctx.gameId}/answer`, { method: 'POST', body: JSON.stringify({ answerText }) })
        document.querySelector('#feedback')!.textContent = result.correct ? `Correct! +${result.awardedPoints}` : 'Wrong'
        ;(document.querySelector<HTMLInputElement>('#ans')!).disabled = true
        ;(document.querySelector<HTMLButtonElement>('#submit')!).disabled = true
      } catch (e: any) { document.querySelector('#feedback')!.textContent = e.message }
    })
  } catch {
    const snapshot = await getGameSnapshot(ctx.gameId).catch(() => null)
    if (snapshot?.state === 'FINISHED') {
      ctx.stopPoll()
      ctx.setView('<section id="center"><h2>Game finished</h2><p>Thanks for playing!</p><button id="home">Back to home</button></section>')
      document.querySelector('#home')!.addEventListener('click', ctx.renderHome)
      return
    }
    ctx.renderHome()
    return
  }
  const poll = window.setInterval(async () => {
    try {
      const round = await getCurrentRound(ctx.gameId)
      if (round.roundId !== roundId) { roundId = round.roundId; await renderPlayerRound(ctx) }
    } catch {
      try {
        const snapshot = await getGameSnapshot(ctx.gameId)
        if (snapshot.state === 'FINISHED') {
          ctx.stopPoll()
          ctx.setView('<section id="center"><h2>Game finished</h2><p>Thanks for playing!</p><button id="home">Back to home</button></section>')
          document.querySelector('#home')!.addEventListener('click', ctx.renderHome)
        }
      } catch { /* Retry. */ }
    }
  }, 2000)
  ctx.setPoll(poll)
}
