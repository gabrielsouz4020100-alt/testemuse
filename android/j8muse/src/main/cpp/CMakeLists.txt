cmake_minimum_required(VERSION 3.22.1)
project(muse_j8 C)
get_filename_component(REPO "${CMAKE_CURRENT_SOURCE_DIR}/../../../../.." ABSOLUTE)
set(CORE "${REPO}/portable/mg_link_setup")
add_library(muse_j8 SHARED bridge.c
    "${CORE}/src/mg_link_setup.c"
    "${CORE}/src/mgls_util.c"
    "${CORE}/src/mg_token_proof.c"
    "${CORE}/src/crypto/mgls_crypto_builtin.c"
    "${CORE}/src/crypto/mgls_uecc.c")
target_include_directories(muse_j8 PRIVATE
    "${CORE}/include" "${CORE}/src" "${CORE}/src/crypto" "${REPO}/protocols")
target_compile_features(muse_j8 PRIVATE c_std_99)
