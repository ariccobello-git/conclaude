import React from 'react';
import {StyleSheet, View} from 'react-native';
import Icon from 'react-native-vector-icons/MaterialCommunityIcons';
import {useGamepadNavigation} from '../utils/useGamepadNavigation';
import {Body, C, EDGE, Hints, Mark, Strong, Title} from './kit';
import {s} from './strings';

export type Item = {
  icon: string;
  title: string;
  help: string;
  value?: string;
  alert?: boolean;
  run: () => void;
};

const SettingsPanel = ({
  active,
  items,
  version,
  onBack,
}: {
  active: boolean;
  items: Item[];
  version?: string;
  onBack: () => void;
}) => {
  const [at, setAt] = React.useState(0);
  useGamepadNavigation({
    enabled: active,
    onUp: () => setAt(a => Math.max(0, a - 1)),
    onDown: () => setAt(a => Math.min(items.length - 1, a + 1)),
    onSelect: () => items[at].run(),
    onBack,
  });
  return (
    <View style={styles.root}>
      <View style={styles.side}>
        <Title>{s('settings')}</Title>
        <View style={styles.grow} />
        <Mark size={40} />
        <Body style={styles.version}>ConClaude Xbox {version || ''}</Body>
      </View>
      <View style={styles.list}>
        {items.map((x, i) => {
          const on = i === at;
          return (
            <View key={x.icon} style={[styles.row, on && styles.rowOn]}>
              <Icon name={x.icon} size={22} color={on ? C.bolt : C.fog} />
              <View style={styles.text}>
                <Strong>{x.title}</Strong>
                {on ? (
                  <Body style={[styles.help, x.alert && {color: C.bolt}]}>
                    {x.help}
                  </Body>
                ) : null}
              </View>
              {x.value ? (
                <Strong style={on ? {color: C.bolt} : {color: C.mist}}>
                  {x.value}
                </Strong>
              ) : null}
            </View>
          );
        })}
      </View>
      <View style={styles.foot}>
        <Hints
          items={[
            ['A', items[at].value ? s('change') : s('open')],
            ['B', s('back')],
          ]}
        />
      </View>
    </View>
  );
};

export default SettingsPanel;

const styles = StyleSheet.create({
  root: {
    flex: 1,
    flexDirection: 'row',
    backgroundColor: C.night,
    paddingHorizontal: EDGE,
    paddingTop: 40,
    paddingBottom: 26,
  },
  side: {width: 270},
  grow: {flex: 1},
  version: {fontSize: 13, color: C.fog, marginTop: 8},
  list: {flex: 1},
  row: {
    minHeight: 54,
    borderRadius: 12,
    paddingHorizontal: 20,
    paddingVertical: 8,
    flexDirection: 'row',
    alignItems: 'center',
  },
  rowOn: {backgroundColor: C.slate, minHeight: 66},
  text: {flex: 1, marginLeft: 18, marginRight: 16},
  help: {fontSize: 14, lineHeight: 19, marginTop: 1},
  foot: {position: 'absolute', right: EDGE, bottom: 16},
});
