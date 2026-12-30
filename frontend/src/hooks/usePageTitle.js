import { useEffect } from 'react';

export function usePageTitle(title) {
  useEffect(() => {
    document.title = title ? `${title} — SpendWise` : 'SpendWise — Understand Your Money. Make Every Rupee Count.';
  }, [title]);
}
