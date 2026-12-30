import React from 'react';
import {Image, StyleSheet, View} from 'react-native';
import {useGamepadNavigation} from '../utils/useGamepadNavigation';
import {
  Action,
  Backdrop,
  Body,
  C,
  EDGE,
  Hints,
  Strong,
  Title,
  nameOf,
  sized,
  useDetails,
} from './kit';
import {s} from './strings';

type Props = {
  active: boolean;
  game: any;
  lang: string;
  starred: boolean;
  notOwned: boolean;
  quotaOver: boolean;
  onPlay: () => void;
  onStar: () => void;
  onBuy: () => void;
  onBack: () => void;
};

const TvGame = (p: Props) => {
  const [at, setAt] = React.useState(0);
  const info = useDetails(p.game, p.lang, 0);
  const actions = [
    {icon: 'play', label: s('play'), run: p.onPlay},
    ...(p.notOwned
      ? [{icon: 'cart-outline', label: s('getGame'), run: p.onBuy}]
      : []),
    {
      icon: p.starred ? 'heart' : 'heart-outline',
      label: p.starred ? s('removeFav') : s('addFav'),
      run: p.onStar,
    },
  ];
  useGamepadNavigation({
    enabled: p.active,
    onLeft: () => setAt(a => Math.max(0, a - 1)),
    onRight: () => setAt(a => Math.min(actions.length - 1, a + 1)),
    onSelect: () => actions[at]?.run(),
    onActionX: p.onPlay,
    onActionY: p.onStar,
    onBack: p.onBack,
  });
  const facts = [
    p.game.PublisherName,
    info?.year,
    ...(info?.genres || p.game.LocalizedCategories || []),
    info?.rating,
  ].filter(Boolean);
  const note = p.notOwned ? s('notOwned') : p.quotaOver ? s('quotaOver') : '';
  return (
    <View style={styles.root}>
      <Backdrop uri={info?.hero ? sized(info.hero, 750, 422) : ''} dim={0.3} />
      <View style={styles.text}>
        <Title numberOfLines={1} style={styles.title}>
          {nameOf(p.game)}
        </Title>
        <Body numberOfLines={1} style={styles.facts}>
          {facts.join(', ')}
        </Body>
        {info?.features.length ? (
          <Body numberOfLines={1} style={styles.facts}>
            {info.features.join(', ')}
          </Body>
        ) : null}
        <Body numberOfLines={note ? 3 : 4} style={styles.long}>
          {(info?.long || p.game.ProductDescription || '').replace(
            /\n{2,}/g,
            '\n',
          )}
        </Body>
        {note ? <Strong style={styles.note}>{note}</Strong> : null}
      </View>
      <View style={styles.actions}>
        {actions.map((a, i) => (
          <Action
            key={a.icon}
            icon={a.icon}
            label={a.label}
            focused={i === at}
          />
        ))}
      </View>
      <View style={styles.shots}>
        {(info?.shots || []).map(u => (
          <Image
            key={u}
            source={{uri: sized(u, 204, 115)}}
            resizeMode="cover"
            style={styles.shot}
          />
        ))}
      </View>
      <View style={styles.foot}>
        <Hints
          items={[
            ['A', s('open')],
            ['X', s('play')],
            ['B', s('back')],
          ]}
        />
      </View>
    </View>
  );
};

export default TvGame;

const styles = StyleSheet.create({
  root: {flex: 1, backgroundColor: C.night, overflow: 'hidden'},
  text: {position: 'absolute', left: EDGE, top: 40, width: 864},
  title: {fontSize: 40, lineHeight: 47, marginBottom: 8},
  facts: {width: 540, color: C.fog, marginBottom: 3},
  long: {width: 540, marginTop: 10, fontSize: 16, lineHeight: 23},
  note: {marginTop: 12, color: C.bolt, fontSize: 15},
  actions: {
    position: 'absolute',
    left: EDGE,
    bottom: 193,
    flexDirection: 'row',
  },
  shots: {
    position: 'absolute',
    left: EDGE,
    right: EDGE,
    bottom: 54,
    flexDirection: 'row',
    justifyContent: 'space-between',
  },
  shot: {width: 204, height: 115, borderRadius: 8, backgroundColor: C.slate},
  foot: {position: 'absolute', right: EDGE, bottom: 14, height: 30},
});
