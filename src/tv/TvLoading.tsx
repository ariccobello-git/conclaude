import React from 'react';
import {Animated, Easing, StyleSheet, View} from 'react-native';
import {Backdrop, Body, C, EDGE, Title, nameOf, sized, useDetails} from './kit';

// Waiting screen: the game's own art with what is happening right now.
const TvLoading = ({
  game,
  text,
  lang = 'it-IT',
}: {
  game?: any;
  text: string;
  lang?: string;
}) => {
  const info = useDetails(game, lang, 0);
  const run = React.useRef(new Animated.Value(0)).current;
  React.useEffect(() => {
    const loop = Animated.loop(
      Animated.timing(run, {
        toValue: 1,
        duration: 1500,
        easing: Easing.inOut(Easing.quad),
        useNativeDriver: true,
      }),
    );
    loop.start();
    return () => loop.stop();
  }, [run]);
  return (
    <View style={styles.root}>
      <Backdrop uri={info?.hero ? sized(info.hero, 750, 422) : ''} />
      <View style={styles.text}>
        {game ? <Title style={styles.title}>{nameOf(game)}</Title> : null}
        <Body style={styles.line}>{text}</Body>
        <View style={styles.track}>
          <Animated.View
            style={[
              styles.beam,
              {
                transform: [
                  {
                    translateX: run.interpolate({
                      inputRange: [0, 1],
                      outputRange: [-110, 360],
                    }),
                  },
                ],
              },
            ]}
          />
        </View>
      </View>
    </View>
  );
};

export default TvLoading;

const styles = StyleSheet.create({
  root: {...StyleSheet.absoluteFillObject, backgroundColor: C.night},
  text: {position: 'absolute', left: EDGE, bottom: 64, width: 600},
  title: {fontSize: 42, lineHeight: 48, marginBottom: 6},
  line: {fontSize: 18, lineHeight: 25, color: C.cloud},
  track: {
    width: 360,
    height: 4,
    borderRadius: 2,
    marginTop: 18,
    overflow: 'hidden',
    backgroundColor: C.dusk,
  },
  beam: {width: 110, height: 4, borderRadius: 2, backgroundColor: C.bolt},
});
