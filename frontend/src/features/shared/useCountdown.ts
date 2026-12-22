import { useEffect, useState } from "react";

// Whole seconds left until a deadline, for a 429's Retry-After. Recomputed from the clock on
// every tick rather than counted down: a background tab runs its timers late, and a counter
// would then show more time left than there is.
// initialSeconds starts it at the first render, for a page that opens on a 429.
export function useCountdown(
  initialSeconds: number | null = null,
): [secondsLeft: number, start: (seconds: number) => void] {
  const [deadline, setDeadline] = useState(() =>
    initialSeconds === null ? null : Date.now() + initialSeconds * 1000,
  );
  const [secondsLeft, setSecondsLeft] = useState(initialSeconds ?? 0);

  useEffect(() => {
    if (deadline === null) {
      return;
    }
    const timer = setInterval(() => {
      const left = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
      setSecondsLeft(left);
      if (left === 0) {
        clearInterval(timer);
      }
    }, 250);
    return () => clearInterval(timer);
  }, [deadline]);

  function start(seconds: number) {
    setSecondsLeft(seconds);
    setDeadline(Date.now() + seconds * 1000);
  }

  return [secondsLeft, start];
}
