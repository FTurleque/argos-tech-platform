// Démontage automatique des vues montées après chaque test de composant ; le profil affiché, état de module, est oublié.
import { enableAutoUnmount } from '@vue/test-utils'
import { afterEach } from 'vitest'
import { oublierProfils } from '../../src/contenu/profil-affiche'

enableAutoUnmount(afterEach)
afterEach(oublierProfils)
