import React from 'react';
import {Platform, StyleProp, StyleSheet, TextStyle} from 'react-native';
import Spinner from 'react-native-loading-spinner-overlay';
import {Wander} from 'react-native-animated-spinkit';
import TvLoading from '../tv/TvLoading';
import {getSettings} from '../store/settingStore';
import {
  DEFAULT_THEME_PRIMARY_COLOR,
  normalizeHexColor,
} from '../utils/themeColor';

type Props = {
  loading: boolean;
  cancelable?: boolean;
  text?: string;
  game?: any;
  textStyle?: StyleProp<TextStyle>;
  closeCb?: () => void;
  onChange?: (value: any) => void;
};

const Loading: React.FC<Props> = ({
  loading,
  cancelable = false,
  text = '',
  game,
  textStyle,
  closeCb,
}) => {
  const settings = getSettings();
  const primaryColor = normalizeHexColor(
    settings.theme_primary_color,
    DEFAULT_THEME_PRIMARY_COLOR,
  );

  if (Platform.isTV) {
    return (
      <Spinner
        // A fixed key: otherwise every new message rebuilds the screen.
        spinnerKey="tv"
        visible={loading}
        cancelable={cancelable}
        animation={'fade'}
        closeCb={closeCb}>
        <TvLoading
          game={game}
          text={text}
          lang={settings.preferred_game_language || 'it-IT'}
        />
      </Spinner>
    );
  }

  return (
    <Spinner
      visible={loading}
      cancelable={cancelable}
      color={primaryColor}
      overlayColor={'rgba(0, 0, 0, 0)'}
      textContent={text}
      textStyle={StyleSheet.flatten([
        styles.spinnerTextStyle,
        {color: primaryColor},
        textStyle,
      ])}
      animation={'fade'}
      customIndicator={<Wander size={50} color={primaryColor} />}
      closeCb={closeCb}
    />
  );
};

const styles = StyleSheet.create({
  spinnerTextStyle: {
    fontWeight: '500',
  },
});

export default Loading;
