import React from 'react';
import {StyleSheet, View} from 'react-native';
import CookieManager from '@react-native-cookies/cookies';
import RNRestart from 'react-native-restart';
import {useIsFocused} from '@react-navigation/native';
import {useSelector} from 'react-redux';
import {getSettings, saveSettings} from '../store/settingStore';
import {clearStreamToken} from '../store/streamTokenStore';
import {clearWebToken} from '../store/webTokenStore';
import {clearXcloudData} from '../store/xcloudStore';
import {clearConsolesData} from '../store/consolesStore';
import SettingsPanel, {Item} from './SettingsPanel';
import {s} from './strings';
import {VERSION} from './version';

const LANGS: [string, string][] = [
  ['it-IT', 'Italiano'],
  ['en-US', 'English'],
];

const TvSettings = ({navigation}: any) => {
  const active = useIsFocused();
  const auth = useSelector((state: any) => state.authentication);
  const [settings, setSettings] = React.useState<any>(getSettings());
  const [asking, setAsking] = React.useState(false);

  React.useEffect(() => {
    if (!asking) {
      return;
    }
    const timer = setTimeout(() => setAsking(false), 5000);
    return () => clearTimeout(timer);
  }, [asking]);

  const set = (patch: any) => {
    const next = {...getSettings(), ...patch};
    saveSettings(next);
    setSettings(next);
  };
  const cycle = (values: any[], now: any) =>
    values[(Math.max(0, values.indexOf(now)) + 1) % values.length];
  const signOut = async () => {
    clearStreamToken();
    clearWebToken();
    clearXcloudData();
    clearConsolesData();
    auth?._tokenStore?.clear?.();
    await CookieManager.clearAll().catch(() => {});
    setTimeout(() => RNRestart.restart(), 300);
  };

  const rate =
    settings.xcloud_bitrate_mode === 'auto'
      ? 0
      : Number(settings.xcloud_bitrate);
  const items: Item[] = [
    {
      icon: 'high-definition-box',
      title: s('quality'),
      help: s('qualityHelp'),
      value:
        settings.resolution === 1081 ? '1080p HQ' : `${settings.resolution}p`,
      run: () =>
        set({resolution: cycle([720, 1080, 1081], settings.resolution)}),
    },
    {
      icon: 'speedometer',
      title: s('bitrate'),
      help: s('bitrateHelp'),
      value: rate ? `${rate} Mbps` : s('auto'),
      run: () => {
        const next = cycle([0, 10, 15, 20, 30], rate);
        set(
          next
            ? {xcloud_bitrate_mode: 'custom', xcloud_bitrate: next}
            : {xcloud_bitrate_mode: 'auto'},
        );
      },
    },
    {
      icon: 'flash',
      title: s('response'),
      help: s('responseHelp'),
      value: settings.fast_response === false ? s('steady') : s('fast'),
      run: () => {
        set({fast_response: settings.fast_response === false});
        setTimeout(() => RNRestart.restart(), 400);
      },
    },
    {
      icon: 'translate',
      title: s('gameLanguage'),
      help: s('gameLanguageHelp'),
      value:
        LANGS.find(l => l[0] === settings.preferred_game_language)?.[1] ||
        settings.preferred_game_language,
      run: () => {
        clearXcloudData();
        set({
          preferred_game_language: cycle(
            LANGS.map(l => l[0]),
            settings.preferred_game_language,
          ),
        });
      },
    },
    {
      icon: 'vibrate',
      title: s('vibration'),
      help: s('vibrationHelp'),
      value: settings.vibration ? s('on') : s('off'),
      run: () => set({vibration: !settings.vibration}),
    },
    {
      icon: 'chart-line',
      title: s('stats'),
      help: s('statsHelp'),
      value: settings.show_performance ? s('on') : s('off'),
      run: () => set({show_performance: !settings.show_performance}),
    },
    {
      icon: 'tune',
      title: s('advanced'),
      help: s('advancedHelp'),
      run: () => navigation.navigate('AdvancedSettings'),
    },
    {
      icon: 'logout',
      title: s('signOut'),
      help: asking ? s('signOutAsk') : s('signOutHelp'),
      alert: asking,
      run: () => (asking ? signOut() : setAsking(true)),
    },
  ];
  return (
    <View style={styles.root}>
      <SettingsPanel
        active={active}
        items={items}
        version={VERSION}
        onBack={() => navigation.goBack()}
      />
    </View>
  );
};

export default TvSettings;

const styles = StyleSheet.create({root: {flex: 1}});
