import {idOf} from './kit';
import type {Section} from './Rail';
import {TvKey, s} from './strings';

const MAX = 20;
const ORDER: TvKey[] = [
  'recent',
  'favorites',
  'gamepass',
  'newest',
  'owned',
  'freeAds',
  'leaving',
  'ubisoft',
];

export const buildSections = (
  groups: Partial<Record<TvKey, any[]>>,
): Section[] =>
  ORDER.map(id => {
    const seen = new Set<string>();
    const full = (groups[id] || []).filter(g => {
      const key = g && idOf(g);
      if (!key || seen.has(key)) {
        return false;
      }
      seen.add(key);
      return true;
    });
    return {
      id,
      title: s(id),
      data: full.slice(0, MAX),
      full,
      total: full.length,
    };
  }).filter(x => x.total > 0);
