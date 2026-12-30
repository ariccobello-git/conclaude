import React from 'react';
import {Animated, Easing, StyleSheet, View} from 'react-native';
import {idOf} from './kit';
import {Card} from './Rail';

const GAP = 16;

const Grid = ({
  data,
  index,
  focused,
  columns,
  width,
  height,
}: {
  data: any[];
  index: number;
  focused: boolean;
  columns: number;
  width: number;
  height: number;
}) => {
  const w = Math.floor((width - GAP * (columns - 1)) / columns);
  const h = Math.round(w * 1.5);
  const step = h + GAP;
  const rows = Math.ceil(data.length / columns);
  const row = Math.floor(index / columns);
  const max = Math.max(0, rows * step - height + 44);
  const offset = Math.min(max, row * step);
  const y = React.useRef(new Animated.Value(-offset)).current;
  React.useEffect(() => {
    Animated.timing(y, {
      toValue: -offset,
      duration: 180,
      easing: Easing.out(Easing.cubic),
      useNativeDriver: true,
    }).start();
  }, [offset, y]);

  const top = Math.max(0, Math.floor(offset / step) - 1);
  const end = Math.min(
    data.length,
    (top + Math.ceil(height / step) + 3) * columns,
  );
  const cells: React.ReactElement[] = [];
  for (let i = top * columns; i < end; i++) {
    const on = focused && i === index;
    cells.push(
      <View
        key={idOf(data[i]) + i}
        style={[
          styles.cell,
          {
            left: (i % columns) * (w + GAP),
            top: 14 + Math.floor(i / columns) * step,
          },
          on && styles.above,
        ]}>
        <Card game={data[i]} w={w} h={h} focused={on} />
      </View>,
    );
  }
  return (
    <View style={[styles.clip, {height}]}>
      <Animated.View
        style={[styles.inner, {width, transform: [{translateY: y}]}]}>
        {cells}
      </Animated.View>
    </View>
  );
};

export default React.memo(Grid);

const styles = StyleSheet.create({
  // Room around the grid so the focus ring is never cut.
  clip: {overflow: 'hidden', marginHorizontal: -10, paddingHorizontal: 10},
  inner: {flex: 1},
  cell: {position: 'absolute'},
  above: {zIndex: 2},
});
