import { useCallback, useEffect, useRef, useState } from 'react'

/**
 * Small data-fetching hook.
 *
 *   const { data, loading, error, reload } = useApi(() => api.users.list({ page }), [page])
 *
 * The fetcher is read through a ref, so it can be an inline arrow function
 * without causing an effect loop; `deps` decides when to refetch.
 */
export function useApi(fetcher, deps = []) {
  const fetcherRef = useRef(fetcher)
  fetcherRef.current = fetcher

  const [state, setState] = useState({ data: null, loading: true, error: null })
  const [nonce, setNonce] = useState(0)
  const reload = useCallback(() => setNonce((n) => n + 1), [])

  useEffect(() => {
    let alive = true
    setState((prev) => ({ ...prev, loading: !prev.data, error: null }))
    fetcherRef
      .current()
      .then((data) => {
        if (alive) setState({ data, loading: false, error: null })
      })
      .catch((error) => {
        if (alive) setState({ data: null, loading: false, error })
      })
    return () => {
      alive = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, nonce])

  return { ...state, reload }
}
