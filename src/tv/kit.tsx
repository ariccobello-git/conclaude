import React from 'react';
import {
  Animated,
  Easing,
  Image,
  PixelRatio,
  StyleSheet,
  Text,
  TextProps,
  View,
} from 'react-native';
import Icon from 'react-native-vector-icons/MaterialCommunityIcons';

export const C = {
  night: '#0E1430',
  slate: '#1E2650',
  dusk: '#2B3A86',
  cloud: '#EEF1FA',
  mist: '#C9D0EC',
  fog: '#A9B2D6',
  bolt: '#FFD34E',
  error: '#FF9B9B',
};

export const EDGE = 48;

export const Title = (p: TextProps) => (
  <Text {...p} style={[styles.title, p.style]} />
);
export const Body = (p: TextProps) => (
  <Text {...p} style={[styles.body, p.style]} />
);
export const Strong = (p: TextProps) => (
  <Text {...p} style={[styles.strong, p.style]} />
);

const rawUrl = (u: any): string => {
  if (!u || typeof u !== 'string') {
    return '';
  }
  return u.startsWith('http') ? u : `https:${u}`;
};

// The store resizes pictures by itself: asking for the exact size keeps
// memory and decoding time low on a small device.
export const sized = (u: any, w: number, h: number): string => {
  const url = rawUrl(u);
  if (!url) {
    return '';
  }
  if (url.indexOf('store-images') === -1) {
    return url;
  }
  const r = Math.min(2, PixelRatio.get());
  return `${url.split('?')[0]}?w=${Math.round(w * r)}&h=${Math.round(
    h * r,
  )}&q=80`;
};

export const poster = (g: any) =>
  g?.Image_Poster?.URL || g?.image_urls?.poster || g?.Image_Tile?.URL || '';
export const tile = (g: any) =>
  g?.Image_Tile?.URL || g?.image_urls?.box_art || g?.Image_Poster?.URL || '';
export const nameOf = (g: any) =>
  g?.ProductTitle || g?.titleName || g?.Title || '';
export const idOf = (g: any) =>
  g?.XCloudTitleId || g?.titleId || g?.productId || nameOf(g);
export const productOf = (g: any) =>
  g?.productId || g?.details?.productId || g?.StoreId || '';

export type Details = {
  hero: string;
  short: string;
  long: string;
  genres: string[];
  year: string;
  rating: string;
  shots: string[];
  features: string[];
};

const cache: Record<string, Details> = {};

const load = async (id: string, lang: string): Promise<Details | null> => {
  const res = await fetch(
    `https://catalog.gamepass.com/v3/products?market=IT&language=${lang}&hydration=RemoteHighSapphire0`,
    {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'ms-cv': '0',
        'calling-app-name': 'Xbox Cloud Gaming Web',
        'calling-app-version': '24.17.63',
      },
      body: JSON.stringify({Products: [id]}),
    },
  );
  const data = await res.json();
  const p: any = Object.values(data?.Products || {})[0];
  if (!p) {
    return null;
  }
  return {
    hero: p.Image_Hero?.URL || p.Screenshots?.[0]?.URL || '',
    short: p.ProductDescriptionShort || '',
    long: p.ProductDescription || '',
    genres: p.LocalizedCategories || [],
    year: String(p.OriginalReleaseDate || '').slice(0, 4),
    rating: p.ContentRating?.LongName || '',
    shots: (p.Screenshots || []).map((x: any) => x.URL).slice(0, 4),
    features: (p.Attributes || [])
      .map((x: any) => x.LocalizedName)
      .filter(Boolean)
      .slice(0, 4),
  };
};

// Art and text of the game in evidence, read only once the choice settles.
export const useDetails = (game: any, lang: string, wait = 260) => {
  const id = productOf(game);
  const [, refresh] = React.useState(0);
  React.useEffect(() => {
    if (!id || cache[id + lang]) {
      return;
    }
    let alive = true;
    let timer: ReturnType<typeof setTimeout>;
    const attempt = (left: number, delay: number) => {
      timer = setTimeout(() => {
        load(id, lang)
          .catch(() => null)
          .then(d => {
            if (d) {
              cache[id + lang] = d;
            }
            if (!alive) {
              return;
            }
            if (d) {
              refresh(n => n + 1);
            } else if (left > 0) {
              attempt(left - 1, 1200);
            }
          });
      }, delay);
    };
    attempt(2, wait);
    return () => {
      alive = false;
      clearTimeout(timer);
    };
  }, [id, lang, wait]);
  return id ? cache[id + lang] : undefined;
};

// Full-screen art that fades in only when it has really been decoded.
export const Backdrop = React.memo(
  ({uri, dim = 0}: {uri: string; dim?: number}) => {
    const [shown, setShown] = React.useState('');
    const fade = React.useRef(new Animated.Value(0)).current;
    const next = React.useRef('');
    React.useEffect(() => {
      next.current = uri;
      if (uri !== shown) {
        Animated.timing(fade, {
          toValue: 0,
          duration: 160,
          useNativeDriver: true,
        }).start(() => setShown(next.current));
      }
      // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [uri]);
    return (
      <View style={StyleSheet.absoluteFill} pointerEvents="none">
        {shown ? (
          <Animated.View style={[styles.art, {opacity: fade}]}>
            <Image
              key={shown}
              source={{uri: shown}}
              resizeMode="cover"
              fadeDuration={0}
              style={StyleSheet.absoluteFill}
              onLoad={() =>
                Animated.timing(fade, {
                  toValue: 1,
                  duration: 320,
                  easing: Easing.out(Easing.quad),
                  useNativeDriver: true,
                }).start()
              }
            />
          </Animated.View>
        ) : null}
        <Image
          source={require('./scrim.png')}
          resizeMode="stretch"
          fadeDuration={0}
          style={styles.scrim}
        />
        {dim ? (
          <View
            style={[
              StyleSheet.absoluteFill,
              {backgroundColor: C.night, opacity: dim},
            ]}
          />
        ) : null}
      </View>
    );
  },
);

const PAD: Record<string, string> = {
  A: '#7FD98B',
  B: '#FF8E8E',
  X: '#8BB8FF',
  Y: '#FFD34E',
};

export const Hints = ({items}: {items: [string, string][]}) => (
  <View style={styles.hints}>
    {items.map(([k, label]) => (
      <View key={k} style={styles.hint}>
        <View style={styles.key}>
          <Text style={[styles.keyText, {color: PAD[k] || C.cloud}]}>{k}</Text>
        </View>
        <Body style={styles.hintText}>{label}</Body>
      </View>
    ))}
  </View>
);

export const Action = ({
  icon,
  label,
  focused,
}: {
  icon?: string;
  label: string;
  focused: boolean;
}) => (
  <View style={[styles.action, focused && styles.actionOn]}>
    {icon ? (
      <Icon name={icon} size={20} color={focused ? C.night : C.cloud} />
    ) : null}
    <Strong style={[styles.actionText, focused && {color: C.night}]}>
      {label}
    </Strong>
  </View>
);

export const Mark = ({size = 30}: {size?: number}) => (
  <Image
    source={require('./mark.png')}
    fadeDuration={0}
    style={{width: size * 1.35, height: size}}
    resizeMode="contain"
  />
);

const styles = StyleSheet.create({
  title: {
    fontFamily: 'BricolageGrotesque-Bold',
    color: C.cloud,
    fontSize: 34,
    lineHeight: 40,
    includeFontPadding: false,
  },
  body: {
    fontFamily: 'Figtree-Regular',
    color: C.mist,
    fontSize: 15,
    lineHeight: 21,
    includeFontPadding: false,
  },
  strong: {
    fontFamily: 'Figtree-SemiBold',
    color: C.cloud,
    fontSize: 16,
    lineHeight: 21,
    includeFontPadding: false,
  },
  art: {position: 'absolute', top: 0, right: 0, width: '78%', height: '76%'},
  scrim: {position: 'absolute', top: 0, left: 0, width: '100%', height: '100%'},
  hints: {flexDirection: 'row', alignItems: 'center'},
  hint: {flexDirection: 'row', alignItems: 'center', marginLeft: 20},
  key: {
    width: 22,
    height: 22,
    borderRadius: 11,
    backgroundColor: '#0B1026',
    alignItems: 'center',
    justifyContent: 'center',
    marginRight: 7,
  },
  keyText: {
    fontFamily: 'Figtree-SemiBold',
    fontSize: 13,
    lineHeight: 16,
    includeFontPadding: false,
  },
  hintText: {fontSize: 14, color: C.cloud},
  action: {
    flexDirection: 'row',
    alignItems: 'center',
    height: 46,
    borderRadius: 23,
    paddingHorizontal: 22,
    marginRight: 12,
    backgroundColor: 'rgba(43,58,134,0.72)',
  },
  actionOn: {backgroundColor: C.bolt},
  actionText: {marginLeft: 8, marginRight: 2},
});
