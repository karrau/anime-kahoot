import { api } from '../api'
import { getCurrentRound, getGameSnapshot, getLeaderboard, type GameContext } from '../game-state'
import { setupYouTube } from '../youtube'

let roundId: number | null = null

export async function renderHostLobby(ctx: GameContext) {
  ctx.stopPoll()
  const snapshot = await getGameSnapshot(ctx.gameId)
  ctx.setView(`
    <section id="center">
      <h2>Lobby</h2>
      <p>Code: <b id="lobby-code">${snapshot.gameCode}</b></p>
      <p>Players: <b id="lobby-players">${snapshot.joinedPlayers}</b>/${snapshot.maxPlayers}</p>
      <p>State: <b id="lobby-state">${snapshot.state}</b></p>
      <div style="display:flex;gap:8px" id="lobby-actions">
        <button id="start">Start game</button>
        <button id="refresh">Refresh</button>
      </div>
      <button id="back">Back</button>
    </section>`)
  document.querySelector('#back')!.addEventListener('click', () => { ctx.stopPoll(); ctx.renderHome() })
  document.querySelector('#refresh')!.addEventListener('click', () => renderHostLobby(ctx))
  document.querySelector('#start')!.addEventListener('click', async () => {
    try { await api(`/v1/game/${ctx.gameId}/start`, { method: 'POST' }); await renderHostRound(ctx) }
    catch (e: any) { alert(e.message) }
  })
  const poll = window.setInterval(async () => {
    try {
      const state = await getGameSnapshot(ctx.gameId)
      if (state.state === 'IN_PROGRESS') { ctx.stopPoll(); await renderHostRound(ctx) }
      else {
        const code = document.querySelector('#lobby-code')
        const players = document.querySelector('#lobby-players')
        const status = document.querySelector('#lobby-state')
        if (code) code.textContent = state.gameCode
        if (players) players.textContent = String(state.joinedPlayers)
        if (status) status.textContent = state.state
      }
    } catch { /* Retry on next poll. */ }
  }, 2000)
  ctx.setPoll(poll)
}

export async function renderHostRound(ctx: GameContext) {
  ctx.stopPoll()
  try {
    const round = await getCurrentRound(ctx.gameId)
    roundId = round.roundId
    ctx.setView(`
      <section id="center">
        <h2>Round ${round.roundNumber}</h2>
        ${round.openingUrl ? `<div class="audio-controls" aria-label="Vooru muusika juhtnupud">
          <button id="start-btn" type="button" hidden>▶ Alusta muusikat</button><button id="restart-btn" type="button">⟲ Korda</button>
          <button id="resume-btn" type="button">▶ Jätka</button><button id="pause-btn" type="button">⏸ Paus</button></div><div id="player" aria-hidden="true"></div>` : '<p>Vooru muusikavideo puudub.</p>'}
        <p>Points: ${round.points} | Ends: ${round.endsAt ?? ''}</p><p>Status: ${round.status}</p>
        <button id="next">Next round</button>
        <aside id="round-leaderboard"><h3>Leaderboard</h3><ol id="lb-rows"></ol></aside>
      </section>`)
    if (round.openingUrl) void setupYouTube(round.openingUrl)
    void refreshHostLeaderboard(ctx)
    document.querySelector('#next')!.addEventListener('click', async () => {
      try {
        try { await api(`/v1/game/${ctx.gameId}/round/close`, { method: 'POST' }) } catch { /* Round may already be closed. */ }
        await api(`/v1/game/${ctx.gameId}/round/next`, { method: 'POST' })
        await renderHostRound(ctx)
      } catch (e: any) { alert(e.message) }
    })
  } catch {
    const snapshot = await getGameSnapshot(ctx.gameId).catch(() => null)
    if (snapshot?.state === 'FINISHED') await renderHostLeaderboard(ctx)
    else {
      alert('Could not load the current round.')
      await renderHostLobby(ctx)
    }
    return
  }
  const poll = window.setInterval(async () => {
    try {
      const round = await getCurrentRound(ctx.gameId)
      if (round.roundId !== roundId) { roundId = round.roundId; await renderHostRound(ctx) }
    } catch {
      try { if ((await getGameSnapshot(ctx.gameId)).state === 'FINISHED') { ctx.stopPoll(); await renderHostLeaderboard(ctx) } } catch { /* Retry. */ }
    }
  }, 2000)
  ctx.setPoll(poll)
}

async function refreshHostLeaderboard(ctx: GameContext) {
  try {
    const entries = await getLeaderboard(ctx.gameId)
    const target = document.querySelector<HTMLOListElement>('#lb-rows')
    if (target) target.innerHTML = entries.map((entry, index) => `<li>${index + 1}. Player ${entry.userId}: ${entry.score}</li>`).join('')
  } catch (e: any) {
    const target = document.querySelector<HTMLOListElement>('#lb-rows')
    if (target) target.textContent = `Could not load scores: ${e.message}`
  }
}

export async function renderHostLeaderboard(ctx: GameContext) {
  ctx.stopPoll()
  try {
    const entries = await getLeaderboard(ctx.gameId)
    ctx.setView(`<section id="center"><h2>Leaderboard</h2><ol>${entries.map(entry => `<li>Player ${entry.userId}: ${entry.score}</li>`).join('')}</ol><div style="display:flex;gap:8px"><button id="back">Back to game</button><button id="home">Back to home</button></div></section>`)
    document.querySelector('#back')!.addEventListener('click', () => renderHostRound(ctx))
    document.querySelector('#home')!.addEventListener('click', ctx.renderHome)
  } catch (e: any) { alert(e.message); ctx.renderHome() }
}
