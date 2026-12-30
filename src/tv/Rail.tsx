import React from 'react';
import {Animated, Easing, Image, StyleSheet, View} from 'react-native';
import {Body, C, EDGE, Strong, idOf, nameOf, poster, sized, tile} from './kit';
import {s} from './strings';

export type Section = {
  id: string;
  title: string;
  data: any[];
  full: any[];
  total: number;
};

export const GAP = 14;
export const sizeOf = (id: string) =>
  id === 'recent' ? {w: 152, h: 152} : {w: 114, h: 171};
export const HEAD = 34;
export const railHeight = (id: string) => HEAD + sizeOf(id).h + 26;

export const Card = React.memo(
  ({
    game,
    w,
    h,
    square,
    focused,
  }: {
    game: any;
    w: number;
    h: number;
    square?: boolean;
    focused: boolean;
  }) => {
    const grow = React.useRef(new Animated.Value(focused ? 1 : 0)).current;
    React.useEffect(() => {
      Animated.timing(grow, {
        toValue: focused ? 1 : 0,
        duration: 130,
        easing: Easing.out(Easing.quad),
        useNativeDriver: true,
      }).start();
    }, [focused, grow]);
    const uri = sized(square ? tile(game) : poster(game), w, h);
    return (
      <Animated.View
        style={{
          width: w,
          height: h,
          transform: [
            {
              scale: grow.interpolate({
                inputRange: [0, 1],
                outputRange: [1, 1.06],
              }),
            },
          ],
        }}>
        <View style={styles.face}>
          <Body numberOfLines={3} style={styles.name}>
            {nameOf(game)}
          </Body>
          {uri ? (
            <Image
              source={{uri}}
              fadeDuration={120}
              resizeMode="cover"
              style={StyleSheet.absoluteFill}
            />
          ) : null}
        </View>
        {focused ? <View style={styles.ring} /> : null}
      </Animated.View>
    );
  },
);

const All = ({
  w,
  h,
  total,
  focused,
}: {
  w: number;
  h: number;
  total: number;
  focused: boolean;
}) => (
  <View style={{width: w, height: h}}>
    <View style={[styles.face, styles.all]}>
      <Strong style={styles.center}>{s('seeAll')}</Strong>
      <Body style={styles.center}>{s('games', {n: total})}</Body>
    </View>
    {focused ? <View style={styles.ring} /> : null}
  </View>
);

// Only the covers near the choice exist at any time, so moving stays light
// even with hundreds of games.
const Rail = ({
  section,
  index,
  focused,
  width,
}: {
  section: Section;
  index: number;
  focused: boolean;
  width: number;
}) => {
  const {w, h} = sizeOf(section.id);
  const step = w + GAP;
  const more = section.total > section.data.length;
  const count = section.data.length + (more ? 1 : 0);
  const max = Math.max(0, count * step - GAP - (width - EDGE * 2));
  const offset = Math.min(max, index * step);
  const x = React.useRef(new Animated.Value(-offset)).current;
  React.useEffect(() => {
    Animated.timing(x, {
      toValue: -offset,
      duration: 170,
      easing: Easing.out(Easing.cubic),
      useNativeDriver: true,
    }).start();
  }, [offset, x]);

  const first = Math.max(0, Math.floor(offset / step) - 2);
  const last = Math.min(count, first + Math.ceil(width / step) + 4);
  const cells: React.ReactElement[] = [];
  for (let i = first; i < last; i++) {
    const on = focused && i === index;
    cells.push(
      <View
        key={i < section.data.length ? idOf(section.data[i]) + i : 'all'}
        style={[styles.cell, {left: EDGE + i * step}, on && styles.above]}>
        {i < section.data.length ? (
          <Card
            game={section.data[i]}
            w={w}
            h={h}
            square={section.id === 'recent'}
            focused={on}
          />
        ) : (
          <All w={w} h={h} total={section.total} focused={on} />
        )}
      </View>,
    );
  }
  return (
    <View style={{height: railHeight(section.id)}}>
      <Strong style={[styles.head, !focused && styles.headOff]}>
        {section.title}
      </Strong>
      <Animated.View style={[styles.strip, {transform: [{translateX: x}]}]}>
        {cells}
      </Animated.View>
    </View>
  );
};

export default React.memo(Rail);

const styles = StyleSheet.create({
  head: {fontSize: 17, height: HEAD, marginLeft: EDGE},
  headOff: {color: C.fog},
  strip: {flex: 1},
  cell: {position: 'absolute', top: 0},
  above: {zIndex: 2},
  face: {
    flex: 1,
    borderRadius: 8,
    overflow: 'hidden',
    backgroundColor: C.slate,
    justifyContent: 'flex-end',
  },
  name: {padding: 10, fontSize: 14, lineHeight: 18, color: C.cloud},
  all: {justifyContent: 'center', backgroundColor: C.dusk},
  center: {textAlign: 'center'},
  ring: {
    position: 'absolute',
    top: -5,
    left: -5,
    right: -5,
    bottom: -5,
    borderRadius: 13,
    borderWidth: 3,
    borderColor: C.bolt,
  },
});
