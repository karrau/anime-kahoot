export const API = '/api'

let token: string | null = localStorage.getItem('token')

export function setToken(value: string | null) {
  token = value
}

export async function api<T = any>(path: string, opts: RequestInit = {}): Promise<T> {
  const headers = new Headers(opts.headers)
  headers.set('Content-Type', 'application/json')
  if (token) headers.set('Authorization', `Bearer ${token}`)

  const res = await fetch(API + path, { ...opts, headers })
  if (!res.ok) throw new Error(`${res.status} ${await res.text().catch(() => '')}`)
  if (res.status === 204) return null as T
  const contentType = res.headers.get('content-type') || ''
  return (contentType.includes('application/json') ? res.json() : res.text()) as Promise<T>
}
