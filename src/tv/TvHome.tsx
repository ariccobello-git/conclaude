import React from 'react';
import {Animated, Easing, Image, StyleSheet, View} from 'react-native';
import Icon from 'react-native-vector-icons/MaterialCommunityIcons';
import {useGamepadNavigation} from '../utils/useGamepadNavigation';
import Grid from './Grid';
import {
  Backdrop,
  Body,
  C,
  EDGE,
  Hints,
  Mark,
  Strong,
  Title,
  nameOf,
  sized,
  useDetails,
} from './kit';
import Rail, {Section, railHeight} from './Rail';
import {TvKey, s} from './strings';

type View_ = 'home' | 'catalog' | 'search';

type Props = {
  active: boolean;
  loading: boolean;
  limited: boolean;
  width: number;
  height: number;
  sections: Section[];
  allGames: any[];
  gamertag: string;
  gamerpic: string;
  lang: string;
  isStarred: (g: any) => boolean;
  onOpen: (g: any) => void;
  onPlay: (g: any) => void;
  onStar: (g: any) => void;
  onSettings: () => void;
  onExit: () => void;
};

const TABS: {id: View_ | 'settings'; icon: string; label: TvKey}[] = [
  {id: 'home', icon: 'home-variant', label: 'home'},
  {id: 'catalog', icon: 'view-grid', label: 'catalog'},
  {id: 'search', icon: 'magnify', label: 'search'},
  {id: 'settings', icon: 'cog', label: 'settings'},
];

const KEYS = 'abcdefghijklmnopqrstuvwxyz0123456789'.split('');
const KEY_COLS = 6;
const RAILS_TOP = 224;

const plain = (x: string) =>
  x
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-z0-9]+/g, ' ');

const Clock = () => {
  const [now, setNow] = React.useState(new Date());
  React.useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 15000);
    return () => clearInterval(timer);
  }, []);
  const two = (n: number) => String(n).padStart(2, '0');
  return (
    <Strong style={styles.clock}>
      {two(now.getHours())}:{two(now.getMinutes())}
    </Strong>
  );
};

const TvHome = (p: Props) => {
  const [view, setView] = React.useState<View_>('home');
  const [wantsBar, setInBar] = React.useState(false);
  const inBar = wantsBar || p.limited;
  const [tab, setTab] = React.useState(0);
  const [row, setRow] = React.useState(0);
  const [cols, setCols] = React.useState<Record<string, number>>({});
  const [genre, setGenre] = React.useState(0);
  const [inGenres, setInGenres] = React.useState(false);
  const [gridAt, setGridAt] = React.useState(0);
  const [group, setGroup] = React.useState<Section | null>(null);
  const [query, setQuery] = React.useState('');
  const [inKeys, setInKeys] = React.useState(true);
  const [keyAt, setKeyAt] = React.useState(0);

  const sections = p.sections;
  const rowAt = Math.min(row, Math.max(0, sections.length - 1));
  const section = sections[rowAt];
  const colOf = (x?: Section) =>
    x
      ? Math.min(
          cols[x.id] || 0,
          x.data.length - (x.total > x.data.length ? 0 : 1),
        )
      : 0;
  const col = colOf(section);

  const pool = group ? group.full : p.allGames;
  const genres = React.useMemo(() => {
    const count: Record<string, number> = {};
    pool.forEach(g =>
      (g.LocalizedCategories || []).forEach((c: string) => {
        count[c] = (count[c] || 0) + 1;
      }),
    );
    return Object.keys(count)
      .sort((a, b) => count[b] - count[a])
      .slice(0, 5);
  }, [pool]);
  const shown = React.useMemo(
    () =>
      genre === 0
        ? pool
        : pool.filter(g =>
            (g.LocalizedCategories || []).includes(genres[genre - 1]),
          ),
    [pool, genre, genres],
  );
  const names = React.useMemo(
    () =>
      view === 'search' ? p.allGames.map(g => ` ${plain(nameOf(g))}`) : [],
    [view, p.allGames],
  );
  const found = React.useMemo(() => {
    const q = plain(query).trim();
    if (!q || view !== 'search') {
      return [];
    }
    const starts: any[] = [];
    const inside: any[] = [];
    names.forEach((n, i) => {
      if (n.startsWith(` ${q}`)) {
        starts.push(p.allGames[i]);
      } else if (n.includes(` ${q}`)) {
        inside.push(p.allGames[i]);
      }
    });
    return [...starts, ...inside].slice(0, 60);
  }, [names, query, view, p.allGames]);

  const columns = view === 'search' ? 4 : 7;
  const list = view === 'search' ? found : shown;
  const at = Math.min(gridAt, Math.max(0, list.length - 1));
  const game =
    view === 'home'
      ? section?.data[col]
      : inKeys && view === 'search'
      ? null
      : list[at];

  const go = (next: View_, from: Section | null = null) => {
    setView(next);
    setGroup(from);
    setGenre(0);
    setGridAt(0);
    setInGenres(false);
    setInKeys(next === 'search');
    setTab(TABS.findIndex(t => t.id === next));
  };
  const choose = (id: View_ | 'settings') => {
    if (id === 'settings') {
      p.onSettings();
      return;
    }
    go(id);
    setInBar(false);
  };
  const press = () => {
    const extra = keyAt - KEYS.length;
    setGridAt(0);
    if (extra < 0) {
      setQuery(q => (q + KEYS[keyAt]).slice(0, 24));
    } else if (extra === 0) {
      setQuery(q => (q && !q.endsWith(' ') ? `${q} ` : q));
    } else if (extra === 1) {
      setQuery(q => q.slice(0, -1));
    } else {
      setQuery('');
    }
  };
  const setCol = (n: number) =>
    section && setCols(c => ({...c, [section.id]: n}));

  const move = (dx: number, dy: number) => {
    if (inBar) {
      if (dx) {
        setTab(t => Math.max(0, Math.min(TABS.length - 1, t + dx)));
      } else if (dy > 0) {
        const id = TABS[tab].id;
        if (id !== 'settings' && id !== view) {
          go(id);
        } else {
          setTab(TABS.findIndex(t => t.id === view));
        }
        setInBar(false);
      }
      return;
    }
    if (view === 'home') {
      if (dy < 0 && rowAt === 0) {
        setInBar(true);
      } else if (dy) {
        setRow(Math.max(0, Math.min(sections.length - 1, rowAt + dy)));
      } else if (section) {
        const end =
          section.data.length - (section.total > section.data.length ? 0 : 1);
        setCol(Math.max(0, Math.min(end, col + dx)));
      }
      return;
    }
    if (view === 'catalog' && inGenres) {
      if (dx) {
        setGenre(g => Math.max(0, Math.min(genres.length, g + dx)));
        setGridAt(0);
      } else if (dy < 0) {
        setInGenres(false);
        setInBar(true);
      } else if (list.length) {
        setInGenres(false);
      }
      return;
    }
    if (view === 'search' && inKeys) {
      const total = KEYS.length + 3;
      const wide = keyAt >= KEYS.length;
      const c = wide ? (keyAt - KEYS.length) * 2 : keyAt % KEY_COLS;
      if (dx) {
        const edge = wide ? keyAt === total - 1 : c === KEY_COLS - 1;
        if (dx > 0 && edge) {
          if (found.length) {
            setInKeys(false);
          }
        } else if (dx > 0 || c > 0) {
          setKeyAt(k => k + dx);
        }
      } else if (dy < 0) {
        if (keyAt < KEY_COLS) {
          setInBar(true);
        } else {
          setKeyAt(wide ? KEYS.length - KEY_COLS + c : keyAt - KEY_COLS);
        }
      } else if (!wide) {
        const next = keyAt + KEY_COLS;
        setKeyAt(next < KEYS.length ? next : KEYS.length + Math.floor(c / 2));
      }
      return;
    }
    // Grid of the catalogue or of the search results.
    if (dx < 0 && at % columns === 0) {
      if (view === 'search') {
        setInKeys(true);
      }
      return;
    }
    if (dx > 0 && at % columns === columns - 1) {
      return;
    }
    if (dy < 0 && at < columns) {
      if (view === 'catalog') {
        setInGenres(true);
      } else {
        setInBar(true);
      }
      return;
    }
    const lastRow = Math.floor((list.length - 1) / columns);
    if (dy > 0 && Math.floor(at / columns) === lastRow) {
      return;
    }
    setGridAt(Math.max(0, Math.min(list.length - 1, at + dx + dy * columns)));
  };

  const select = () => {
    if (inBar) {
      choose(TABS[tab].id);
    } else if (view === 'search' && inKeys) {
      press();
    } else if (view === 'catalog' && inGenres) {
      if (list.length) {
        setInGenres(false);
      }
    } else if (view === 'home' && section && col === section.data.length) {
      go('catalog', section);
    } else if (game) {
      p.onOpen(game);
    }
  };
  const back = () => {
    if (view === 'search' && inKeys && query) {
      setQuery(q => q.slice(0, -1));
    } else if (view === 'search' && !inKeys) {
      setInKeys(true);
    } else if (view !== 'home') {
      go('home');
      setInBar(false);
    } else if (rowAt > 0 && !inBar) {
      setRow(0);
    } else if (!inBar) {
      setInBar(true);
    } else {
      p.onExit();
    }
  };

  useGamepadNavigation({
    enabled: p.active,
    onUp: () => move(0, -1),
    onDown: () => move(0, 1),
    onLeft: () => move(-1, 0),
    onRight: () => move(1, 0),
    onSelect: select,
    onBack: back,
    onActionX: () => {
      if (!inBar && game) {
        p.onPlay(game);
      }
    },
    onActionY: () => {
      if (!inBar && game) {
        p.onStar(game);
      }
    },
  });

  const info = useDetails(view === 'home' ? game : null, p.lang);
  const railY = React.useRef(new Animated.Value(0)).current;
  const above = sections
    .slice(0, rowAt)
    .reduce((sum, x) => sum + railHeight(x.id), 0);
  React.useEffect(() => {
    Animated.timing(railY, {
      toValue: -above,
      duration: 200,
      easing: Easing.out(Easing.cubic),
      useNativeDriver: true,
    }).start();
  }, [above, railY]);

  const empty = !sections.length && !p.allGames.length;
  const starred = game ? p.isStarred(game) : false;
  const hints: [string, string][] =
    inBar || !game
      ? [
          ['A', s('open')],
          ['B', view === 'home' ? s('exit') : s('back')],
        ]
      : [
          ['A', s('details')],
          ['X', s('play')],
          ['Y', starred ? s('removeFav') : s('addFav')],
        ];

  return (
    <View style={styles.root}>
      <Backdrop
        uri={
          view === 'home' && !p.limited && info?.hero
            ? sized(info.hero, 750, 422)
            : ''
        }
      />

      <View style={styles.bar}>
        <View style={styles.who}>
          {p.gamerpic ? (
            <Image source={{uri: p.gamerpic}} style={styles.pic} />
          ) : (
            <Mark size={26} />
          )}
          <Strong numberOfLines={1} style={styles.tag}>
            {p.gamertag}
          </Strong>
        </View>
        <View style={styles.tabs}>
          {TABS.map((t, i) => {
            const on = inBar && i === tab;
            const here = t.id === view;
            return (
              <View
                key={t.id}
                style={[
                  styles.tab,
                  here && styles.tabHere,
                  on && styles.tabOn,
                ]}>
                <Icon name={t.icon} size={19} color={on ? C.night : C.cloud} />
                {on || here ? (
                  <Strong style={[styles.tabText, on && {color: C.night}]}>
                    {s(t.label)}
                  </Strong>
                ) : null}
              </View>
            );
          })}
        </View>
        <Clock />
      </View>

      {p.limited || empty ? (
        <View style={styles.middle}>
          <Mark size={64} />
          <Title style={styles.middleTitle}>
            {p.limited ? s('noCloud') : s('loadingCatalog')}
          </Title>
          {p.limited ? <Body>{s('noCloudHelp')}</Body> : null}
        </View>
      ) : null}

      {view === 'home' && section && !p.limited ? (
        <>
          <View style={styles.info}>
            {game ? (
              <>
                <Title numberOfLines={1} style={styles.infoTitle}>
                  {nameOf(game)}
                </Title>
                <Body numberOfLines={1} style={styles.meta}>
                  {[
                    game.PublisherName,
                    ...(info?.genres || game.LocalizedCategories || []).slice(
                      0,
                      2,
                    ),
                    info?.year,
                  ]
                    .filter(Boolean)
                    .join(', ')}
                </Body>
                <Body numberOfLines={2} style={styles.short}>
                  {info?.short || info?.long.split('\n')[0] || ''}
                </Body>
              </>
            ) : (
              <>
                <Title style={styles.infoTitle}>{section.title}</Title>
                <Body>{s('games', {n: section.total})}</Body>
              </>
            )}
          </View>
          <View style={styles.rails}>
            <Animated.View style={{transform: [{translateY: railY}]}}>
              {sections.map((x, i) =>
                Math.abs(i - rowAt) > 2 ? (
                  <View key={x.id} style={{height: railHeight(x.id)}} />
                ) : (
                  <Rail
                    key={x.id}
                    section={x}
                    index={colOf(x)}
                    focused={!inBar && i === rowAt}
                    width={p.width}
                  />
                ),
              )}
            </Animated.View>
          </View>
        </>
      ) : null}

      {view === 'catalog' && !p.limited ? (
        <View style={styles.page}>
          <View style={styles.pageHead}>
            <Title style={styles.pageTitle}>
              {group ? group.title : s('catalog')}
            </Title>
            <View style={styles.genres}>
              {[s('allGenres'), ...genres].map((g, i) => (
                <View
                  key={g}
                  style={[
                    styles.genre,
                    i === genre && styles.genreHere,
                    inGenres && !inBar && i === genre && styles.tabOn,
                  ]}>
                  <Strong
                    style={[
                      styles.genreText,
                      inGenres && !inBar && i === genre && {color: C.night},
                    ]}>
                    {g}
                  </Strong>
                </View>
              ))}
            </View>
          </View>
          <Grid
            data={list}
            index={at}
            focused={!inBar && !inGenres}
            columns={7}
            width={p.width - EDGE * 2}
            height={p.height - 128}
          />
        </View>
      ) : null}

      {view === 'search' && !p.limited ? (
        <View style={[styles.page, styles.split]}>
          <View style={styles.keys}>
            <View style={styles.field}>
              <Strong
                numberOfLines={1}
                style={[styles.query, !query && {color: C.fog}]}>
                {query || s('typeToSearch')}
              </Strong>
            </View>
            <View style={styles.pad}>
              {KEYS.map((k, i) => {
                const on = inKeys && !inBar && keyAt === i;
                return (
                  <View key={k} style={[styles.letter, on && styles.tabOn]}>
                    <Strong style={[styles.letterText, on && {color: C.night}]}>
                      {k}
                    </Strong>
                  </View>
                );
              })}
              {['keyboard-space', 'backspace-outline', 'close'].map((k, i) => {
                const on = inKeys && !inBar && keyAt === KEYS.length + i;
                return (
                  <View
                    key={k}
                    style={[styles.letter, styles.wide, on && styles.tabOn]}>
                    <Icon name={k} size={20} color={on ? C.night : C.cloud} />
                  </View>
                );
              })}
            </View>
          </View>
          <View style={styles.results}>
            {found.length ? (
              <Grid
                data={found}
                index={at}
                focused={!inBar && !inKeys}
                columns={4}
                width={p.width - EDGE * 2 - 332}
                height={p.height - 82}
              />
            ) : (
              <Body style={styles.none}>
                {query.trim() ? s('noResults') : s('searchHint')}
              </Body>
            )}
          </View>
        </View>
      ) : null}

      <View style={styles.foot}>
        <Hints items={hints} />
      </View>
    </View>
  );
};

export default TvHome;

const styles = StyleSheet.create({
  root: {flex: 1, backgroundColor: C.night, overflow: 'hidden'},
  bar: {
    height: 40,
    marginTop: 22,
    marginHorizontal: EDGE,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  who: {width: 220, flexDirection: 'row', alignItems: 'center'},
  pic: {width: 34, height: 34, borderRadius: 17},
  tag: {marginLeft: 11, flexShrink: 1},
  tabs: {flexDirection: 'row'},
  tab: {
    height: 38,
    minWidth: 46,
    borderRadius: 19,
    paddingHorizontal: 13,
    marginHorizontal: 4,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
  },
  tabHere: {backgroundColor: 'rgba(43,58,134,0.72)'},
  tabOn: {backgroundColor: C.bolt},
  tabText: {marginLeft: 8, fontSize: 15},
  clock: {width: 220, textAlign: 'right', fontSize: 18},
  middle: {flex: 1, alignItems: 'center', justifyContent: 'center'},
  middleTitle: {fontSize: 26, marginTop: 18, marginBottom: 6},
  info: {height: RAILS_TOP - 82, marginTop: 20, marginLeft: EDGE, width: 560},
  infoTitle: {marginBottom: 5},
  meta: {color: C.fog, marginBottom: 7},
  short: {width: 480},
  rails: {
    position: 'absolute',
    top: RAILS_TOP,
    left: 0,
    right: 0,
    bottom: 0,
    overflow: 'hidden',
  },
  page: {flex: 1, marginHorizontal: EDGE, marginTop: 20},
  pageHead: {
    height: 46,
    flexDirection: 'row',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
  },
  pageTitle: {fontSize: 26, lineHeight: 34},
  genres: {flexDirection: 'row'},
  genre: {
    height: 34,
    borderRadius: 17,
    paddingHorizontal: 14,
    justifyContent: 'center',
    marginLeft: 6,
  },
  genreHere: {backgroundColor: 'rgba(43,58,134,0.9)'},
  genreText: {fontSize: 14},
  split: {flexDirection: 'row'},
  keys: {width: 300, marginRight: 32},
  field: {
    height: 46,
    borderRadius: 10,
    paddingHorizontal: 16,
    justifyContent: 'center',
    backgroundColor: C.slate,
    marginBottom: 14,
  },
  query: {fontSize: 18, lineHeight: 24},
  pad: {flexDirection: 'row', flexWrap: 'wrap'},
  letter: {
    width: 50,
    height: 44,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  wide: {width: 100},
  letterText: {fontSize: 18, lineHeight: 24},
  results: {flex: 1},
  none: {marginTop: 12, fontSize: 17},
  foot: {
    position: 'absolute',
    right: EDGE - 14,
    bottom: 14,
    height: 36,
    paddingRight: 14,
    borderRadius: 18,
    backgroundColor: 'rgba(14,20,48,0.94)',
    justifyContent: 'center',
  },
});
