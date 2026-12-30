import 'react-native';
import React from 'react';
import renderer, {act} from 'react-test-renderer';

let keys: any[] = [];
jest.mock('../src/utils/useGamepadNavigation', () => ({
  useGamepadNavigation: (h: any) => {
    (globalThis as any).tvKeys = h;
  },
}));
jest.mock('react-native-vector-icons/MaterialCommunityIcons', () => 'Icon');
jest.mock('react-native-qrcode-svg', () => 'QRCode');

import TvHome from '../src/tv/TvHome';
import TvGame from '../src/tv/TvGame';
import TvLoading from '../src/tv/TvLoading';
import TvWelcome from '../src/tv/TvWelcome';
import {buildSections} from '../src/tv/sections';

const games = Array.from({length: 40}, (_, i) => ({
  XCloudTitleId: `G${i}`,
  ProductTitle: `Gioco ${i}`,
  productId: `P${i}`,
  LocalizedCategories: [i % 2 ? 'Azione' : 'Sport'],
}));
const press = (k: string) => act(() => (globalThis as any).tvKeys[k]?.());
const text = (tree: any) => JSON.stringify(tree.toJSON());

beforeEach(() => {
  keys = [];
  jest.useFakeTimers();
  (globalThis as any).fetch = () =>
    Promise.resolve({json: () => Promise.resolve({Products: {}})});
});

const home = (extra: any = {}) => (
  <TvHome
    active
    loading={false}
    limited={false}
    width={960}
    height={540}
    sections={buildSections({recent: games.slice(0, 3), gamepass: games})}
    allGames={games}
    gamertag="Io"
    gamerpic=""
    lang="it-IT"
    isStarred={() => false}
    onOpen={g => keys.push(['open', g.ProductTitle])}
    onPlay={g => keys.push(['play', g.ProductTitle])}
    onStar={() => {}}
    onSettings={() => keys.push(['settings'])}
    onExit={() => keys.push(['exit'])}
    {...extra}
  />
);

it('moves through rows, opens and plays the chosen game', () => {
  let tree: any;
  act(() => {
    tree = renderer.create(home());
  });
  press('onRight');
  press('onSelect');
  press('onDown');
  press('onRight');
  press('onRight');
  press('onActionX');
  expect(keys).toEqual([
    ['open', 'Gioco 1'],
    ['play', 'Gioco 2'],
  ]);
  act(() => tree.unmount());
});

it('reaches settings, and back leaves only from the top', () => {
  let tree: any;
  act(() => {
    tree = renderer.create(home());
  });
  press('onDown');
  press('onBack');
  press('onBack');
  expect(keys).toEqual([]);
  press('onBack');
  expect(keys).toEqual([['exit']]);
  ['onRight', 'onRight', 'onRight', 'onSelect'].forEach(press);
  expect(keys[1]).toEqual(['settings']);
  act(() => tree.unmount());
});

it('survives an empty catalogue and an account without cloud', () => {
  let tree: any;
  for (const extra of [{sections: [], allGames: []}, {limited: true}]) {
    act(() => {
      tree = renderer.create(home(extra));
    });
    ['onDown', 'onRight', 'onSelect', 'onActionX', 'onUp'].forEach(press);
    act(() => tree.unmount());
  }
  expect(keys).toEqual([]);
});

it('draws the game, waiting and sign-in screens', () => {
  const none = () => {};
  const trees: any[] = [];
  act(() => {
    trees.push(
      renderer.create(
        <TvGame
          active
          game={games[0]}
          lang="it-IT"
          starred={false}
          notOwned
          quotaOver={false}
          onPlay={none}
          onStar={none}
          onBuy={none}
          onBack={none}
        />,
      ),
      renderer.create(<TvLoading text="Carico" game={games[0]} />),
      renderer.create(
        <TvWelcome
          active
          busy=""
          canSignInHere
          code={{user_code: 'AB', verification_uri: 'https://x', expires_in: 9}}
          onSignIn={none}
          onPhone={none}
          onCancelCode={none}
          onExit={none}
        />,
      ),
    );
  });
  expect(text(trees[0])).toContain('Gioco 0');
  expect(text(trees[1])).toContain('Carico');
  expect(text(trees[2])).toContain('AB');
  act(() => trees.forEach(x => x.unmount()));
});
