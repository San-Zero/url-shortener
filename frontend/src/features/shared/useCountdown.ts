import { useEffect, useState } from "react";

// Whole seconds left until a deadline, for a 429's Retry-After. Recomputed from the clock on
// every tick rather than counted down: a background tab runs its timers late, and a counter
// would then show more time left than there is.
export function useCountdown(): [secondsLeft: number, start: (seconds: number) => void] {
  const [deadline, setDeadline] = useState<number | null>(null);
  const [secondsLeft, setSecondsLeft] = useState(0);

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
