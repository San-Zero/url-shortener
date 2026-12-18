import { useParams } from 'react-router'

export function StatsPage() {
  const { code } = useParams()
  return <h1>Stats for {code}</h1>
}
