import { useEffect } from 'react';

/**
 * Observes elements matching `[data-reveal]` within an optional container ref
 * and adds `.is-revealed` as they approach the viewport. Guarantees fast
 * scrolling or environments without IntersectionObserver never leave elements hidden.
 */
export function useRevealOnScroll(containerRef) {
  useEffect(() => {
    const root = containerRef?.current || document;
    const targets = Array.from(root.querySelectorAll('[data-reveal]'));
    if (targets.length === 0) return undefined;

    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const revealAll = () => {
      targets.forEach((el) => el.classList.add('is-revealed'));
    };

    if (prefersReduced || typeof IntersectionObserver === 'undefined') {
      revealAll();
      return undefined;
    }

    const revealInView = () => {
      const viewBottom = window.innerHeight + 60;
      targets.forEach((el) => {
        if (el.classList.contains('is-revealed')) return;
        const rect = el.getBoundingClientRect();
        if (rect.top <= viewBottom) {
          el.classList.add('is-revealed');
        }
      });
    };

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting || entry.boundingClientRect.top < window.innerHeight) {
            entry.target.classList.add('is-revealed');
            observer.unobserve(entry.target);
          }
        });
      },
      {
        threshold: 0.04,
        rootMargin: '0px 0px -20px 0px',
      }
    );

    targets.forEach((el) => observer.observe(el));
    revealInView();

    // Scroll safety sweep so ultra-fast jumps never leave sections blank
    const onScroll = () => revealInView();
    window.addEventListener('scroll', onScroll, { passive: true });
    const safetyTimer = window.setTimeout(revealAll, 1600);

    return () => {
      observer.disconnect();
      window.removeEventListener('scroll', onScroll);
      window.clearTimeout(safetyTimer);
    };
  }, [containerRef]);
}
